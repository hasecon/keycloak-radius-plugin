'use strict';

// Run with: node --test "Examples/lib/*.test.js"

const assert = require('node:assert/strict');
const crypto = require('node:crypto');
const dgram = require('node:dgram');
const {test} = require('node:test');

const {accessRequest, encodeAccessRequest, hidePassword} = require('./radius-client');

const SECRET = 'a-shared-secret-for-the-test';
const ACCEPT = 2;
const REJECT = 3;

function hmac(secret, data) {
    return crypto.createHmac('md5', secret).update(data).digest();
}

/** Checks the Message-Authenticator of a request the way a server does. */
function requestIsSigned(request, secret) {
    assert.equal(request[20], 80, 'Message-Authenticator is the first attribute');
    const zeroed = Buffer.from(request);
    zeroed.fill(0, 22, 38);
    return hmac(secret, zeroed).equals(request.subarray(22, 38));
}

/** An answer as a server builds it: Message-Authenticator first, then the authenticator. */
function reply(request, code, secret, {signed = true} = {}) {
    const attributes = signed ? Buffer.concat([Buffer.from([80, 18]), Buffer.alloc(16)])
        : Buffer.from([18, 4, 0x6e, 0x6f]);
    const packet = Buffer.concat([Buffer.alloc(20), attributes]);
    packet[0] = code;
    packet[1] = request[1];
    packet.writeUInt16BE(packet.length, 2);
    request.copy(packet, 4, 4, 20);
    if (signed) {
        hmac(secret, packet).copy(packet, 22);
    }
    crypto.createHash('md5').update(packet).update(secret).digest().copy(packet, 4);
    return packet;
}

/** A server on this machine that answers every request with what `answer` returns. */
async function server(t, answer) {
    const socket = dgram.createSocket('udp4');
    const received = [];
    socket.on('message', (request, sender) => {
        received.push(request);
        const packet = answer(request, received.length);
        if (packet) {
            socket.send(packet, sender.port, sender.address);
        }
    });
    await new Promise((resolve) => socket.bind(0, '127.0.0.1', resolve));
    t.after(() => socket.close());
    return {port: socket.address().port, received};
}

function request(port, more = {}) {
    return accessRequest({
        host: '127.0.0.1', port, secret: SECRET, userName: 'alice', password: 'correct horse',
        timeout: 100, retries: 1, ...more,
    });
}

test('the password is hidden as in the example of RFC 2865 section 7.1', () => {
    const hidden = hidePassword('arctangent', Buffer.from('xyzzy5461'),
        Buffer.from('0f403f9473978057bd83d5cb98f4227a', 'hex'));
    assert.equal(hidden.toString('hex'), '0dbe708d93d413ce3196e43f782a0aee');
});

test('a long password takes more blocks, each hidden with the one before', () => {
    const authenticator = crypto.randomBytes(16);
    const hidden = hidePassword('p'.repeat(40), Buffer.from(SECRET), authenticator);
    assert.equal(hidden.length, 48);
    assert.throws(() => hidePassword('p'.repeat(129), Buffer.from(SECRET), authenticator));
});

test('the request holds the attributes the examples send', () => {
    const packet = encodeAccessRequest({
        identifier: 7, authenticator: Buffer.alloc(16, 1), secret: SECRET, userName: 'alice',
        password: 'pw', realm: 'example', nasIp: '192.168.88.1',
    });
    assert.equal(packet[0], 1);
    assert.equal(packet[1], 7);
    assert.equal(packet.readUInt16BE(2), packet.length);
    assert.ok(requestIsSigned(packet, SECRET));
    const hex = packet.toString('hex');
    assert.ok(hex.includes('0107' + Buffer.from('alice').toString('hex')));
    assert.ok(hex.includes('0406c0a85801'));
    assert.ok(hex.includes('1a0f00003a8c0909' + Buffer.from('example').toString('hex')));
});

test('an address that is not IPv4 is refused', async () => {
    await assert.rejects(request(1812, {nasIp: 'router.example'}), /NAS-IP-Address/);
});

test('Access-Accept and Access-Reject are told apart', async (t) => {
    const accepting = await server(t, (packet) => reply(packet, ACCEPT, SECRET));
    assert.equal((await request(accepting.port)).code, 'Access-Accept');
    assert.ok(requestIsSigned(accepting.received[0], SECRET));

    const rejecting = await server(t, (packet) => reply(packet, REJECT, SECRET));
    assert.equal((await request(rejecting.port)).code, 'Access-Reject');
});

test('the same packet is sent again when no answer comes', async (t) => {
    const slow = await server(t, (packet, count) => (count < 2 ? null
        : reply(packet, ACCEPT, SECRET)));
    assert.equal((await request(slow.port)).code, 'Access-Accept');
    assert.equal(slow.received.length, 2);
    assert.deepEqual(slow.received[0], slow.received[1]);
});

test('an answer signed with another secret does not count', async (t) => {
    const forged = await server(t, (packet) => reply(packet, ACCEPT, 'another secret'));
    await assert.rejects(request(forged.port), /No answer .* 2 attempt.*Response Authenticator/);
});

test('an answer without Message-Authenticator does not count', async (t) => {
    const old = await server(t, (packet) => reply(packet, ACCEPT, SECRET, {signed: false}));
    await assert.rejects(request(old.port), /no Message-Authenticator/);
});

test('an answer with a changed code does not count', async (t) => {
    const changed = await server(t, (packet) => {
        const answer = reply(packet, REJECT, SECRET);
        answer[0] = ACCEPT;
        return answer;
    });
    await assert.rejects(request(changed.port), /No answer/);
});
