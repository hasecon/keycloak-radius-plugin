package com.github.vzakharchenko.radius.it.support;

import javax.net.ssl.KeyManagerFactory;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.TrustManagerFactory;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.KeyStore;
import java.security.PrivateKey;
import java.security.cert.Certificate;
import java.security.cert.CertificateFactory;
import java.security.spec.PKCS8EncodedKeySpec;
import java.util.Base64;

/**
 * A RADIUS over TLS device (RFC 6614), written against the RFC with the JDK only. The
 * certificates are the test-only files under resources/radsec.
 */
public final class RadSecTestClient implements AutoCloseable {

    /** The shared secret of every RADIUS over TLS connection. */
    public static final String SECRET = "radsec";
    private static final int TIMEOUT_MILLIS = 8000;

    private final SSLSocket socket;
    private final RadiusTestClient codec = new RadiusTestClient("localhost", 1, SECRET);

    private RadSecTestClient(SSLSocket socket) {
        this.socket = socket;
    }

    /** @param identity the certificate to present, or null for none */
    public static RadSecTestClient connect(String host, int port, String identity)
            throws IOException {
        SSLSocket socket = (SSLSocket) context(identity).getSocketFactory()
                .createSocket(host, port);
        socket.setSoTimeout(TIMEOUT_MILLIS);
        socket.startHandshake();
        return new RadSecTestClient(socket);
    }

    private static byte[] resource(String name) throws IOException {
        try (InputStream in = RadSecTestClient.class.getResourceAsStream("/radsec/" + name)) {
            if (in == null) {
                throw new IOException("no test resource radsec/" + name);
            }
            return in.readAllBytes();
        }
    }

    private static Certificate certificate(String name) throws IOException,
            GeneralSecurityException {
        return CertificateFactory.getInstance("X.509").generateCertificate(
                new java.io.ByteArrayInputStream(resource(name + ".pem")));
    }

    private static PrivateKey privateKey(String name) throws IOException,
            GeneralSecurityException {
        String pem = new String(resource(name + ".key"), StandardCharsets.US_ASCII)
                .replaceAll("-----[A-Z ]+-----", "").replaceAll("\\s", "");
        return KeyFactory.getInstance("EC")
                .generatePrivate(new PKCS8EncodedKeySpec(Base64.getDecoder().decode(pem)));
    }

    private static SSLContext context(String identity) throws IOException {
        try {
            char[] password = "test".toCharArray();
            KeyStore trust = KeyStore.getInstance(KeyStore.getDefaultType());
            trust.load(null, null);
            trust.setCertificateEntry("ca", certificate("ca"));
            TrustManagerFactory trustManagers = TrustManagerFactory
                    .getInstance(TrustManagerFactory.getDefaultAlgorithm());
            trustManagers.init(trust);
            KeyStore keys = KeyStore.getInstance(KeyStore.getDefaultType());
            keys.load(null, null);
            if (identity != null) {
                keys.setKeyEntry("device", privateKey(identity), password,
                        new Certificate[]{certificate(identity)});
            }
            KeyManagerFactory keyManagers = KeyManagerFactory
                    .getInstance(KeyManagerFactory.getDefaultAlgorithm());
            keyManagers.init(keys, password);
            SSLContext context = SSLContext.getInstance("TLS");
            context.init(keyManagers.getKeyManagers(), trustManagers.getTrustManagers(), null);
            return context;
        } catch (GeneralSecurityException e) {
            throw new IOException("cannot set up TLS for the test client", e);
        }
    }

    /** Builds and checks packets with the RadSec secret. */
    public RadiusTestClient codec() {
        return codec;
    }

    public String protocol() {
        return socket.getSession().getProtocol();
    }

    public String cipherSuite() {
        return socket.getSession().getCipherSuite();
    }

    /** Writes each piece as a TLS record of its own, a moment apart. */
    public void send(byte[]... pieces) throws IOException {
        for (int i = 0; i < pieces.length; i++) {
            if (i > 0) {
                pause();
            }
            socket.getOutputStream().write(pieces[i]);
            socket.getOutputStream().flush();
        }
    }

    private static void pause() {
        try {
            Thread.sleep(150);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    /** @return several packets as one piece */
    public static byte[] together(byte[]... packets) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        for (byte[] packet : packets) {
            out.writeBytes(packet);
        }
        return out.toByteArray();
    }

    /**
     * Reads one RADIUS packet from the stream.
     *
     * @return the packet, or null if the server ended the connection or stayed silent
     */
    public byte[] receive() {
        try {
            InputStream in = socket.getInputStream();
            byte[] header = in.readNBytes(4);
            if (header.length < 4) {
                return null;
            }
            int length = (header[2] & 0xff) << 8 | header[3] & 0xff;
            byte[] packet = new byte[length];
            System.arraycopy(header, 0, packet, 0, 4);
            return in.readNBytes(packet, 4, length - 4) == length - 4 ? packet : null;
        } catch (IOException e) {
            // a TLS alert, a reset or a timeout
            return null;
        }
    }

    /** Reads one reply and checks it against the request it answers. */
    public RadiusTestClient.Reply receive(byte[] requestAuthenticator) {
        byte[] packet = receive();
        return packet == null ? null
                : codec.verify(packet, packet.length, requestAuthenticator);
    }

    /** @return true if the server ends the connection within the given time */
    public boolean closedByServer(int millis) {
        try {
            socket.setSoTimeout(millis);
            return socket.getInputStream().read() < 0;
        } catch (java.net.SocketTimeoutException e) {
            return false;
        } catch (IOException e) {
            return true;
        }
    }

    @Override
    public void close() {
        try {
            socket.close();
        } catch (IOException e) {
            // nothing to do for a test client
        }
    }
}
