package com.github.vzakharchenko.radius.radius.handlers;

import com.github.vzakharchenko.radius.providers.IRadiusProxyProvider;
import com.github.vzakharchenko.radius.radius.handlers.session.AuthOutcome;
import com.github.vzakharchenko.radius.radius.handlers.session.IAuthRequestInitialization;
import com.github.vzakharchenko.radius.test.AbstractRadiusTest;
import io.netty.channel.ChannelHandlerContext;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Test;
import org.tinyradius.packet.AccessRequest;
import org.tinyradius.packet.RadiusPacket;
import org.tinyradius.packet.RadiusPackets;
import org.tinyradius.server.RequestCtx;
import org.tinyradius.server.ResponseCtx;
import org.tinyradius.util.RadiusEndpoint;

import java.net.InetSocketAddress;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.testng.Assert.assertEquals;
import static org.tinyradius.packet.PacketType.ACCESS_ACCEPT;
import static org.tinyradius.packet.PacketType.ACCESS_REJECT;

/** The answer of the upstream RADIUS server decides, and a local reject is final. */
public class ProxyDecisionTest extends AbstractRadiusTest {
    private final AuthHandler authHandler = new AuthHandler();
    private RequestCtx requestCtx;
    private IRadiusProxyProvider proxyProvider;
    @Mock
    private ChannelHandlerContext channelHandlerContext;
    @Mock
    private IAuthRequestInitialization authRequestInitialization;

    @BeforeMethod
    public void beforeMethods() {
        AccessRequest accessRequest = new AccessRequest(realDictionary,
                7, new byte[16], "test", "p");
        requestCtx = new RequestCtx(accessRequest, new RadiusEndpoint(
                new InetSocketAddress("127.0.0.1", 0), "testSecret"));
        when(radiusAuthProtocolFactory.create(any(), any())).thenReturn(authProtocol);
        when(authProtocol.verifyPassword()).thenReturn(true);
        when(authProtocol.prepareAnswer(any())).thenAnswer(i -> i.getArgument(0));
        reset(channelHandlerContext);
        reset(authRequestInitialization);
        when(authRequestInitialization.init(any(), any(), any(), any())).thenReturn(true);
        proxyProvider = getProvider(IRadiusProxyProvider.class);
        reset(proxyProvider);
        authHandler.postInit(keycloakSessionFactory);
        authHandler.setAuthRequestInitialization(authRequestInitialization);
    }

    private int sentPacketType() {
        ArgumentCaptor<Object> captor = ArgumentCaptor.forClass(Object.class);
        verify(channelHandlerContext).writeAndFlush(captor.capture());
        return ((ResponseCtx) captor.getValue()).getResponse().getType();
    }

    private void upstreamAnswers(RadiusPacket answer) {
        when(proxyProvider.prepare(any(), any())).thenReturn(localAnswer -> answer);
    }

    private RadiusPacket packet(int type) {
        return RadiusPackets.create(realDictionary, type, 7);
    }

    @Test
    public void upstreamAcceptKeepsTheAccept() {
        upstreamAnswers(packet(ACCESS_ACCEPT));
        authHandler.channelReadRadius(channelHandlerContext, requestCtx);
        assertEquals(sentPacketType(), ACCESS_ACCEPT);
    }

    @Test
    public void upstreamRejectOverrulesTheLocalAccept() {
        upstreamAnswers(packet(ACCESS_REJECT));
        authHandler.channelReadRadius(channelHandlerContext, requestCtx);
        assertEquals(sentPacketType(), ACCESS_REJECT);
    }

    @Test
    public void failingProxyRejects() {
        when(proxyProvider.prepare(any(), any())).thenReturn(localAnswer -> {
            throw new IllegalStateException("upstream unreachable");
        });
        authHandler.channelReadRadius(channelHandlerContext, requestCtx);
        assertEquals(sentPacketType(), ACCESS_REJECT);
    }

    @Test
    public void proxyWithoutAnAnswerRejects() {
        upstreamAnswers(null);
        authHandler.channelReadRadius(channelHandlerContext, requestCtx);
        assertEquals(sentPacketType(), ACCESS_REJECT);
    }

    @Test
    public void upstreamIsNotAskedAfterALocalReject() {
        when(authProtocol.verifyPassword()).thenReturn(false);
        when(authProtocol.verifyPassword(any())).thenReturn(false);
        authHandler.channelReadRadius(channelHandlerContext, requestCtx);
        assertEquals(sentPacketType(), ACCESS_REJECT);
        verify(proxyProvider, never()).prepare(any(), any());
    }

    /** The audit event and the lockout count follow the answer that is really sent. */
    @Test
    public void outcomeIsReportedAfterTheUpstreamServerAnswered() {
        upstreamAnswers(packet(ACCESS_REJECT));
        authHandler.channelReadRadius(channelHandlerContext, requestCtx);
        verify(authRequestInitialization).afterAuth(eq(AuthOutcome.REFUSED), any(), any());
    }

    @Test
    public void acceptIsReportedAsAccepted() {
        upstreamAnswers(packet(ACCESS_ACCEPT));
        authHandler.channelReadRadius(channelHandlerContext, requestCtx);
        verify(authRequestInitialization).afterAuth(eq(AuthOutcome.ACCEPTED), any(), any());
    }

    @Test
    public void wrongPasswordIsReportedAsWrongCredentials() {
        when(authProtocol.verifyPassword()).thenReturn(false);
        when(authProtocol.verifyPassword(any())).thenReturn(false);
        authHandler.channelReadRadius(channelHandlerContext, requestCtx);
        verify(authRequestInitialization).afterAuth(eq(AuthOutcome.WRONG_CREDENTIALS), any(), any());
    }

    /** H5: a right password with an OTP code that was used before is a wrong credential. */
    @Test
    public void usedOtpCodeRejects() {
        when(authProtocol.consumeOtp()).thenReturn(false);
        authHandler.channelReadRadius(channelHandlerContext, requestCtx);
        assertEquals(sentPacketType(), ACCESS_REJECT);
        verify(authRequestInitialization).afterAuth(eq(AuthOutcome.WRONG_CREDENTIALS), any(), any());
        verify(proxyProvider, never()).prepare(any(), any());
    }

    /** A user who points at an upstream server that cannot be used is not let in. */
    @Test
    public void unusableProxyConfigurationRejects() {
        when(proxyProvider.prepare(any(), any()))
                .thenThrow(new IllegalStateException("upstream is not defined"));
        authHandler.channelReadRadius(channelHandlerContext, requestCtx);
        assertEquals(sentPacketType(), ACCESS_REJECT);
        verify(authRequestInitialization).afterAuth(eq(AuthOutcome.REFUSED), any(), any());
    }

    /** The upstream server is asked after the first transaction ended, not inside it. */
    @Test
    public void upstreamIsAskedOutsideTheTransaction() {
        when(proxyProvider.prepare(any(), any())).thenReturn(localAnswer -> {
            verify(session).close();
            return packet(ACCESS_ACCEPT);
        });
        authHandler.channelReadRadius(channelHandlerContext, requestCtx);
        assertEquals(sentPacketType(), ACCESS_ACCEPT);
        verify(session, times(2)).close();
    }

    /** The answer leaves after the commit; if the commit fails, the answer is a reject. */
    @Test
    public void failedCommitRejects() {
        upstreamAnswers(packet(ACCESS_ACCEPT));
        doThrow(new IllegalStateException("database is gone"))
                .when(session).close();
        authHandler.channelReadRadius(channelHandlerContext, requestCtx);
        assertEquals(sentPacketType(), ACCESS_REJECT);
    }
}
