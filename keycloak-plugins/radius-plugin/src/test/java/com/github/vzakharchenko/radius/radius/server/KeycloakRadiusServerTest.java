package com.github.vzakharchenko.radius.radius.server;

import com.github.vzakharchenko.radius.models.CidrRange;
import com.github.vzakharchenko.radius.models.NasClient;
import com.github.vzakharchenko.radius.models.RadiusServerSettings;
import com.github.vzakharchenko.radius.test.AbstractRadiusTest;
import com.github.vzakharchenko.radius.test.ModelBuilder;
import com.github.vzakharchenko.radius.providers.IRadiusAccountHandlerProvider;
import com.github.vzakharchenko.radius.providers.IRadiusAuthHandlerProvider;
import com.github.vzakharchenko.radius.radius.wire.RadiusWire;
import io.netty.channel.Channel;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.EventLoopGroup;
import io.netty.channel.SimpleChannelInboundHandler;
import io.netty.channel.nio.NioEventLoopGroup;
import io.netty.channel.socket.DatagramPacket;
import org.mockito.stubbing.Answer;
import org.testng.annotations.Test;

import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertTrue;
import static org.testng.Assert.assertNotNull;
import static org.testng.Assert.assertNull;

public class KeycloakRadiusServerTest extends AbstractRadiusTest {

    /** A server whose own threads are done with the mocks, see RadiusServerTestSupport. */
    private KeycloakRadiusServer started() {
        KeycloakRadiusServer server = new KeycloakRadiusServer(session);
        RadiusServerTestSupport.awaitStarted(server);
        return server;
    }

    @Test
    public void testServer() {
        KeycloakRadiusServer keycloakRadiusServer = started();
        try {
            keycloakRadiusServer.init(realmModel);
            assertNotNull(keycloakRadiusServer.getServer());
            keycloakRadiusServer.close();
        } finally {
            RadiusServerTestSupport.stop(keycloakRadiusServer);
        }
    }

    /**
     * Keycloak starts the server in a session and closes that session right after. A network
     * thread that still uses it then, changes the session while it is being closed: Keycloak
     * fails to start, now and then.
     */
    @Test
    public void sessionOfTheStartIsOnlyUsedByTheThreadThatStarts() {
        Set<Thread> users = ConcurrentHashMap.newKeySet();
        Answer<Object> handlers = invocation -> {
            users.add(Thread.currentThread());
            return mock((Class<?>) invocation.getArgument(0));
        };
        when(session.getProvider(IRadiusAuthHandlerProvider.class)).thenAnswer(handlers);
        when(session.getProvider(IRadiusAccountHandlerProvider.class)).thenAnswer(handlers);

        KeycloakRadiusServer keycloakRadiusServer = started();
        try {
            assertEquals(users, Set.of(Thread.currentThread()));
        } finally {
            RadiusServerTestSupport.stop(keycloakRadiusServer);
        }
    }

    @Test
    public void testServerSkipStart() {
        RadiusServerSettings serverSettings = new RadiusServerSettings();
        serverSettings.setUseUdpRadius(false);
        when(configuration.getRadiusSettings()).thenReturn(serverSettings);
        KeycloakRadiusServer keycloakRadiusServer = new KeycloakRadiusServer(session);
        assertNull(keycloakRadiusServer.getServer());
    }

    @Test
    public void radiusPasswordActionIsOfferedWhenALegacyProtocolIsAllowed() {
        KeycloakRadiusServer keycloakRadiusServer = started();
        try {
            assertTrue(keycloakRadiusServer.init(realmModel));
            verify(realmModel).addRequiredActionProvider(any());
        } finally {
            RadiusServerTestSupport.stop(keycloakRadiusServer);
        }
    }

    @Test
    public void radiusPasswordActionIsNotOfferedForPapOnly() {
        KeycloakRadiusServer keycloakRadiusServer = started();
        try {
            RadiusServerSettings papOnly = ModelBuilder.createRadiusServerSettings();
            papOnly.setNasClients(List.of(NasClient.builder("pap-only")
                    .addresses(List.of(CidrRange.parse("192.0.2.9")))
                    .secret("pap-only-Secret-2345").build()));
            when(configuration.getRadiusSettings()).thenReturn(papOnly);
            assertFalse(keycloakRadiusServer.init(realmModel));
            verify(realmModel, never()).addRequiredActionProvider(any());
        } finally {
            RadiusServerTestSupport.stop(keycloakRadiusServer);
        }
    }

    @Override
    protected List<? extends Object> resetMock() {
        return null;
    }

    /**
     * A RADIUS packet may be 4096 bytes long. Netty's own buffer for a datagram holds 2048
     * bytes and drops the rest, so a long request arrived cut off and was refused.
     */
    @Test
    public void aDatagramOfTheLongestPacketIsReadWhole() throws Exception {
        EventLoopGroup group = new NioEventLoopGroup(1);
        CompletableFuture<Integer> received = new CompletableFuture<>();
        try {
            Channel channel = KeycloakRadiusServer.bootstrap(group)
                    .handler(new SimpleChannelInboundHandler<DatagramPacket>() {
                        @Override
                        protected void channelRead0(ChannelHandlerContext ctx,
                                                    DatagramPacket datagram) {
                            received.complete(datagram.content().readableBytes());
                        }
                    }).bind(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0))
                    .sync().channel();
            byte[] longest = new byte[RadiusWire.MAX_LENGTH];
            try (DatagramSocket socket = new DatagramSocket()) {
                socket.send(new java.net.DatagramPacket(longest, longest.length,
                        channel.localAddress()));
            }
            assertEquals(received.get(10, TimeUnit.SECONDS).intValue(), RadiusWire.MAX_LENGTH);
        } finally {
            group.shutdownGracefully();
        }
    }
}
