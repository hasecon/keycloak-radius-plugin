package com.github.vzakharchenko.radsec.server;

import com.github.vzakharchenko.radius.models.RadSecSettings;
import com.github.vzakharchenko.radius.radius.wire.RadiusWire;
import io.netty.channel.ChannelHandler;
import io.netty.channel.ChannelInitializer;
import io.netty.channel.socket.SocketChannel;
import io.netty.handler.codec.LengthFieldBasedFrameDecoder;
import io.netty.handler.ssl.SslContext;
import io.netty.handler.timeout.IdleStateHandler;

/**
 * The handlers of one RADIUS over TLS connection, from the socket inwards: connection limit,
 * TLS, idle timer, recognition of the device, framing of the byte stream into RADIUS packets
 * (the length is in bytes 3 and 4 of each packet), integrity checks, codec, request handler.
 */
public class RadSecChannelInitializer extends ChannelInitializer<SocketChannel> {

    private static final int LENGTH_OFFSET = 2;
    private static final int LENGTH_SIZE = 2;

    private final SslContext tls;
    private final RadSecSettings settings;
    private final ChannelHandler limit;
    private final ChannelHandler codec;
    private final ChannelHandler handler;

    public RadSecChannelInitializer(SslContext tls, RadSecSettings settings,
                                    ChannelHandler codec, ChannelHandler handler) {
        super();
        this.tls = tls;
        this.settings = settings;
        this.limit = new ConnectionLimit(settings.getMaxConnections());
        this.codec = codec;
        this.handler = handler;
    }

    /**
     * Cuts the byte stream into RADIUS packets. The length field counts the whole packet,
     * its own four leading bytes included; a length above the RADIUS maximum is an error.
     */
    public static ChannelHandler frameDecoder() {
        return new LengthFieldBasedFrameDecoder(RadiusWire.MAX_LENGTH, LENGTH_OFFSET,
                LENGTH_SIZE, -(LENGTH_OFFSET + LENGTH_SIZE), 0);
    }

    @Override
    protected void initChannel(SocketChannel ch) {
        ch.pipeline().addLast(limit,
                tls.newHandler(ch.alloc()),
                new IdleStateHandler(settings.getIdleTimeoutSeconds(), 0, 0),
                new RadSecPeerAuthenticator(settings),
                frameDecoder(),
                new RadSecFrameGuard(),
                codec,
                handler);
    }
}
