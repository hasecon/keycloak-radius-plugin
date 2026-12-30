package com.github.vzakharchenko.radsec.server;

import com.github.vzakharchenko.radius.models.RadSecSettings;
import com.github.vzakharchenko.radsec.test.RadSecTestSettings;
import io.netty.buffer.UnpooledByteBufAllocator;
import io.netty.channel.ChannelHandler;
import io.netty.channel.ChannelInboundHandlerAdapter;
import io.netty.channel.ChannelPipeline;
import io.netty.channel.socket.SocketChannel;
import io.netty.handler.codec.LengthFieldBasedFrameDecoder;
import io.netty.handler.ssl.SslHandler;
import io.netty.handler.timeout.IdleStateHandler;
import org.mockito.ArgumentCaptor;
import org.testng.annotations.Test;

import java.util.List;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertSame;
import static org.testng.Assert.assertTrue;

public class RadSecChannelInitializerTest {

    /** The order is the security design: nothing is parsed before TLS and recognition. */
    @Test
    public void handlersFromTheSocketInwards() {
        RadSecSettings settings = RadSecTestSettings.settings(List.of(),
                List.of(RadSecTestSettings.FINGERPRINT));
        ChannelHandler codec = new ChannelInboundHandlerAdapter();
        ChannelHandler handler = new ChannelInboundHandlerAdapter();
        SocketChannel channel = mock(SocketChannel.class);
        ChannelPipeline pipeline = mock(ChannelPipeline.class);
        when(channel.pipeline()).thenReturn(pipeline);
        when(channel.alloc()).thenReturn(UnpooledByteBufAllocator.DEFAULT);

        new RadSecChannelInitializer(RadSecTls.serverContext(settings), settings, codec,
                handler).initChannel(channel);

        ArgumentCaptor<ChannelHandler[]> captor = ArgumentCaptor.forClass(ChannelHandler[].class);
        verify(pipeline).addLast(captor.capture());
        List<ChannelHandler> handlers = List.of(captor.getValue());
        assertEquals(handlers.size(), 8);
        assertTrue(handlers.get(0) instanceof ConnectionLimit);
        assertTrue(handlers.get(1) instanceof SslHandler);
        assertTrue(handlers.get(2) instanceof IdleStateHandler);
        assertTrue(handlers.get(3) instanceof RadSecPeerAuthenticator);
        assertTrue(handlers.get(4) instanceof LengthFieldBasedFrameDecoder);
        assertTrue(handlers.get(5) instanceof RadSecFrameGuard);
        assertSame(handlers.get(6), codec);
        assertSame(handlers.get(7), handler);
    }
}
