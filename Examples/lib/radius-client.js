'use strict';

/*
 * A small RADIUS client for the examples: one PAP Access-Request over UDP and its answer.
 * It needs nothing but Node.js.
 *
 * The request carries the Message-Authenticator attribute, which version 2 of the plugin
 * requires, and an answer counts only with a correct Response Authenticator and a correct
 * Message-Authenticator (RFC 2865, RFC 3579, and the measures against BlastRADIUS).
 *
 * Demonstration code. It knows the handful of attributes the examples send and no others.
 */

const crypto = require('node:crypto');
const dgram = require('node:dgram');
const net = require('node:net');

const ACCESS_REQUEST = 1;
const REPLY_CODES = {2: 'Access-Accept', 3: 'Access-Reject', 11: 'Access-Challenge'};

const USER_NAME = 1;
const USER_PASSWORD = 2;
const NAS_IP_ADDRESS = 4;
const VENDOR_SPECIFIC = 26;
const MESSAGE_AUTHENTICATOR = 80;
const MIKROTIK = 14988;
const MIKROTIK_REALM = 9;

const HEADER_LENGTH = 20;
const AUTHENTICATOR_OFFSET = 4;
const BLOCK = 16;
const MAX_VALUE_LENGTH = 253;
const MAX_PASSWORD_LENGTH = 128;

function md5(...parts) {
    const digest = crypto.createHash('md5');
    parts.forEach((part) => digest.update(part));
    return digest.digest();
}

function hmacMd5(secret, data) {
    return crypto.createHmac('md5', secret).update(data).digest();
}

function attribute(type, value) {
    if (value.length > MAX_VALUE_LENGTH) {
        throw new Error(`attribute ${type} is longer than ${MAX_VALUE_LENGTH} bytes`);
    }
    return Buffer.concat([Buffer.from([type, value.length + 2]), value]);
}

/** User-Password as RFC 2865 section 5.2 hides it. */
function hidePassword(password, secret, authenticator) {
    const clear = Buffer.from(password, 'utf8');
    if (clear.length > MAX_PASSWORD_LENGTH) {
        throw new Error(`the password is longer than ${MAX_PASSWORD_LENGTH} bytes`);
    }
    const hidden = Buffer.alloc(Math.max(BLOCK, Math.ceil(clear.length / BLOCK) * BLOCK));
    clear.copy(hidden);
    let previous = authenticator;
    for (let offset = 0; offset < hidden.length; offset += BLOCK) {
        const mask = md5(secret, previous);
        for (let i = 0; i < BLOCK; i += 1) {
            hidden[offset + i] ^= mask[i];
        }
        previous = hidden.subarray(offset, offset + BLOCK);
    }
    return hidden;
}

function nasIpAddress(address) {
    if (!net.isIPv4(address)) {
        throw new Error('NAS-IP-Address must be an IPv4 address, such as 192.168.88.1');
    }
    return Buffer.from(address.split('.').map(Number));
}

function mikrotikRealm(realm) {
    const vendor = Buffer.alloc(4);
    vendor.writeUInt32BE(MIKROTIK);
    return Buffer.concat([vendor, attribute(MIKROTIK_REALM, Buffer.from(realm, 'utf8'))]);
}

/**
 * Builds the Access-Request. Message-Authenticator is the first attribute; its value is the
 * HMAC-MD5 over the whole packet, computed while the value itself is sixteen zero bytes.
 */
function encodeAccessRequest({identifier, authenticator, secret, userName, password, realm, nasIp}) {
    const key = Buffer.from(secret, 'utf8');
    const attributes = [
        attribute(MESSAGE_AUTHENTICATOR, Buffer.alloc(BLOCK)),
        attribute(USER_NAME, Buffer.from(userName, 'utf8')),
        attribute(USER_PASSWORD, hidePassword(password, key, authenticator)),
    ];
    if (nasIp) {
        attributes.push(attribute(NAS_IP_ADDRESS, nasIpAddress(nasIp)));
    }
    if (realm) {
        attributes.push(attribute(VENDOR_SPECIFIC, mikrotikRealm(realm)));
    }
    const body = Buffer.concat(attributes);
    const header = Buffer.alloc(HEADER_LENGTH);
    header.writeUInt8(ACCESS_REQUEST, 0);
    header.writeUInt8(identifier, 1);
    header.writeUInt16BE(HEADER_LENGTH + body.length, 2);
    authenticator.copy(header, AUTHENTICATOR_OFFSET);
    const packet = Buffer.concat([header, body]);
    hmacMd5(key, packet).copy(packet, HEADER_LENGTH + 2);
    return packet;
}

function readAttributes(packet) {
    const attributes = [];
    let offset = HEADER_LENGTH;
    while (offset < packet.length) {
        const length = packet[offset + 1];
        if (offset + 2 > packet.length || length < 2 || offset + length > packet.length) {
            throw new Error('the attributes do not fit in the packet');
        }
        attributes.push({
            type: packet[offset],
            offset: offset + 2,
            value: packet.subarray(offset + 2, offset + length),
        });
        offset += length;
    }
    return attributes;
}

function sameBytes(a, b) {
    return a.length === b.length && crypto.timingSafeEqual(a, b);
}

/**
 * Checks an answer against the request it belongs to.
 *
 * @return {{code: string, attributes: {type: number, value: Buffer}[]}}
 * @throws Error when the datagram is not a trustworthy answer to this request
 */
function decodeReply(datagram, request, secret) {
    const key = Buffer.from(secret, 'utf8');
    if (datagram.length < HEADER_LENGTH) {
        throw new Error('shorter than a RADIUS header');
    }
    const length = datagram.readUInt16BE(2);
    if (length < HEADER_LENGTH || length > datagram.length) {
        throw new Error('wrong length field');
    }
    const reply = datagram.subarray(0, length);
    const code = REPLY_CODES[reply[0]];
    if (!code || reply[1] !== request[1]) {
        throw new Error('not an answer to this request');
    }
    // both checks are computed with the Request Authenticator in place of the answer's own
    const signed = Buffer.from(reply);
    request.copy(signed, AUTHENTICATOR_OFFSET, AUTHENTICATOR_OFFSET, HEADER_LENGTH);
    const responseAuthenticator = reply.subarray(AUTHENTICATOR_OFFSET, HEADER_LENGTH);
    if (!sameBytes(md5(signed, key), responseAuthenticator)) {
        throw new Error('wrong Response Authenticator');
    }
    const attributes = readAttributes(reply);
    const proof = attributes.filter((item) => item.type === MESSAGE_AUTHENTICATOR);
    if (proof.length !== 1 || proof[0].value.length !== BLOCK) {
        throw new Error('no Message-Authenticator');
    }
    signed.fill(0, proof[0].offset, proof[0].offset + BLOCK);
    if (!sameBytes(hmacMd5(key, signed), proof[0].value)) {
        throw new Error('wrong Message-Authenticator');
    }
    return {code, attributes: attributes.map(({type, value}) => ({type, value}))};
}

function noAnswer(host, port, attempts, ignored, reason) {
    const others = ignored ? ` ${ignored} other packet(s) were ignored (${reason}).` : '';
    return new Error(`No answer from ${host}:${port} after ${attempts} attempt(s).${others}`
        + ' A RADIUS server does not answer a request from an address it does not know, or'
        + ' one signed with another shared secret.');
}

/**
 * Sends one Access-Request with PAP and waits for the answer.
 *
 * @param {object} options
 * @param {string} options.secret shared secret of this client in radius.config
 * @param {string} options.userName
 * @param {string} options.password
 * @param {string} [options.realm] sent as the Mikrotik-Realm attribute
 * @param {string} [options.nasIp] sent as NAS-IP-Address
 * @param {string} [options.host=localhost]
 * @param {number} [options.port=1812]
 * @param {number} [options.timeout=2500] milliseconds to wait for each attempt
 * @param {number} [options.retries=3] how often the same request is sent again
 * @return {Promise<{code: string, attributes: {type: number, value: Buffer}[]}>} code is
 * Access-Accept, Access-Reject or Access-Challenge
 */
function accessRequest(options) {
    const {secret, host = 'localhost', port = 1812, timeout = 2500, retries = 3} = options;
    return new Promise((resolve, reject) => {
        if (!secret) {
            throw new Error('the shared secret is missing');
        }
        const request = encodeAccessRequest({
            ...options,
            userName: options.userName || '',
            password: options.password || '',
            identifier: crypto.randomInt(256),
            authenticator: crypto.randomBytes(BLOCK),
        });
        const socket = dgram.createSocket('udp4');
        let attempts = 0;
        let ignored = 0;
        let reason = '';
        let timer = null;
        let done = false;
        const finish = (settle, value) => {
            if (!done) {
                done = true;
                clearTimeout(timer);
                socket.close();
                settle(value);
            }
        };
        // a repeat is the same packet, so the server recognises it as one
        const send = () => {
            if (attempts > retries) {
                finish(reject, noAnswer(host, port, attempts, ignored, reason));
                return;
            }
            attempts += 1;
            socket.send(request);
            timer = setTimeout(send, timeout);
        };
        socket.on('error', (error) => finish(reject, error));
        socket.on('message', (datagram) => {
            let reply;
            try {
                reply = decodeReply(datagram, request, secret);
            } catch (error) {
                // somebody else's packet, or a forged one: keep waiting for the real answer
                ignored += 1;
                reason = error.message;
                return;
            }
            finish(resolve, reply);
        });
        // a connected socket receives from this server only
        socket.connect(port, host, send);
    });
}

module.exports = {accessRequest, encodeAccessRequest, decodeReply, hidePassword};
