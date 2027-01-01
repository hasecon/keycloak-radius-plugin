package com.github.vzakharchenko.radius.load.support;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetSocketAddress;
import java.net.SocketTimeoutException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * Throws datagrams at the server at a fixed rate, whatever they hold, and keeps what comes
 * back. It does not wait for a reply and does not send anything again: it plays a sender that
 * does not keep to the protocol.
 */
public final class PacketThrower {

    /**
     * @param sent    datagrams that were sent
     * @param replies the datagrams that came back, in the order they were read
     */
    public record Thrown(long sent, List<byte[]> replies) {
    }

    /** Replies are kept up to this number; no scenario expects more. */
    private static final int MOST_REPLIES = 100_000;
    private static final int BUFFER = 4096;
    private static final int BURSTS_A_SECOND = 100;
    private static final int LISTEN_MILLIS = 2000;
    private static final int SOCKET_WAIT_MILLIS = 20;

    private final InetSocketAddress server;

    public PacketThrower(InetSocketAddress server) {
        this.server = server;
    }

    /**
     * Sends the packets in turn, again and again, then listens two seconds for replies.
     *
     * @param sockets   the number of ports to send from; a server tells senders apart by
     *                  address and port, so a packet that is repeated from one socket is a
     *                  retransmission, and from another a new request
     * @param perSecond datagrams a second
     */
    public Thrown send(List<byte[]> packets, int sockets, int perSecond, int seconds) {
        List<DatagramSocket> open = new ArrayList<>(sockets);
        try {
            for (int number = 0; number < sockets; number++) {
                open.add(new DatagramSocket());
            }
            long sent = flood(open, packets, perSecond, seconds);
            return new Thrown(sent, replies(open));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        } finally {
            open.forEach(DatagramSocket::close);
        }
    }

    private long flood(List<DatagramSocket> sockets, List<byte[]> packets, int perSecond,
                       int seconds) throws IOException, InterruptedException {
        int burst = Math.max(1, perSecond / BURSTS_A_SECOND);
        long started = System.nanoTime();
        long end = started + TimeUnit.SECONDS.toNanos(seconds);
        long sent = 0;
        for (long round = 1; System.nanoTime() < end; round++) {
            for (int number = 0; number < burst; number++) {
                byte[] packet = packets.get((int) (sent % packets.size()));
                sockets.get((int) (sent % sockets.size()))
                        .send(new DatagramPacket(packet, packet.length, server));
                sent++;
            }
            long next = started + round * TimeUnit.SECONDS.toNanos(1) / BURSTS_A_SECOND;
            long wait = next - System.nanoTime();
            if (wait > 0) {
                TimeUnit.NANOSECONDS.sleep(wait);
            }
        }
        return sent;
    }

    private static List<byte[]> replies(List<DatagramSocket> sockets) throws IOException {
        List<byte[]> replies = new ArrayList<>();
        byte[] buffer = new byte[BUFFER];
        long end = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(LISTEN_MILLIS);
        do {
            for (DatagramSocket socket : sockets) {
                socket.setSoTimeout(SOCKET_WAIT_MILLIS);
                // what arrived during the flood waits in the socket
                while (replies.size() < MOST_REPLIES) {
                    DatagramPacket received = new DatagramPacket(buffer, buffer.length);
                    try {
                        socket.receive(received);
                    } catch (SocketTimeoutException e) {
                        break;
                    }
                    replies.add(Arrays.copyOf(buffer, received.getLength()));
                }
            }
        } while (System.nanoTime() < end);
        return replies;
    }
}
