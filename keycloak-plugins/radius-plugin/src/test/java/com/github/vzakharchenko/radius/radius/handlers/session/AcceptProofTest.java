package com.github.vzakharchenko.radius.radius.handlers.session;

import com.github.vzakharchenko.radius.models.CidrRange;
import com.github.vzakharchenko.radius.models.NasClient;
import com.github.vzakharchenko.radius.test.AbstractRadiusTest;
import com.github.vzakharchenko.radius.test.ModelBuilder;
import org.keycloak.common.util.Time;
import org.keycloak.crypto.Algorithm;
import org.keycloak.crypto.KeyUse;
import org.keycloak.crypto.KeyWrapper;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Test;
import org.tinyradius.attribute.Attributes;
import org.tinyradius.attribute.RadiusAttribute;
import org.tinyradius.packet.AccountingRequest;
import org.tinyradius.packet.RadiusPacket;
import org.tinyradius.packet.RadiusPackets;

import javax.crypto.spec.SecretKeySpec;
import java.util.Arrays;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertTrue;

public class AcceptProofTest extends AbstractRadiusTest {

    private static final int CLASS = 25;
    private static final int ACCESS_ACCEPT = 2;

    private AccountingRequest accounting;

    @BeforeMethod
    public void beforeMethod() {
        accounting = new AccountingRequest(realDictionary, 1, new byte[16]);
        device(ModelBuilder.ipClient());
    }

    private void device(NasClient client) {
        when(session.getAttribute("RADIUS_NAS_CLIENT", NasClient.class)).thenReturn(client);
    }

    private byte[] proofOfAnAccept() {
        RadiusPacket accept = RadiusPackets.create(realDictionary, ACCESS_ACCEPT, 1);
        AcceptProof.addTo(accept, session, realmModel, userModel);
        List<RadiusAttribute> proofs = accept.getAttributes(CLASS);
        assertEquals(proofs.size(), 1);
        return proofs.getFirst().getValue();
    }

    private boolean accepted(byte[] proof) {
        accounting.addAttribute(Attributes.createAttribute(realDictionary, -1, CLASS, proof));
        return AcceptProof.isIn(accounting, session, realmModel, userModel);
    }

    @Test
    public void proofOfAnAcceptIsRecognisedInTheAccountingRecord() {
        assertTrue(accepted(proofOfAnAccept()));
    }

    @Test
    public void proofSitsNextToAClassAttributeOfTheAdministrator() {
        accounting.addAttribute(Attributes.createAttribute(realDictionary, -1, CLASS,
                "OU=staff;".getBytes()));
        assertFalse(AcceptProof.isIn(accounting, session, realmModel, userModel));
        assertTrue(accepted(proofOfAnAccept()));
    }

    @Test
    public void recordWithoutClassHasNoProof() {
        assertFalse(AcceptProof.isIn(accounting, session, realmModel, userModel));
    }

    @Test
    public void changedProofIsRefused() {
        byte[] proof = proofOfAnAccept();
        proof[proof.length - 1] ^= 1;
        assertFalse(accepted(proof));
    }

    @Test
    public void proofWithAnotherRandomNumberIsRefused() {
        byte[] proof = proofOfAnAccept();
        proof[12] ^= 1; // the first byte after the time
        assertFalse(accepted(proof));
    }

    /** Otherwise two logins of a user in the same second would share one proof. */
    @Test
    public void twoProofsOfTheSameSecondDiffer() {
        long now = Time.currentTimeSeconds();
        byte[] first = AcceptProof.issue(session, realmModel, userModel, now);
        byte[] second = AcceptProof.issue(session, realmModel, userModel, now);
        assertFalse(Arrays.equals(first, second));
        assertTrue(accepted(first));
        assertTrue(accepted(second));
    }

    @Test
    public void proofIsTakenByTheFirstAccountingSession() {
        byte[] proof = proofOfAnAccept();
        assertTrue(AcceptProof.claim(session, proof, "session-1"));
        assertTrue(AcceptProof.claim(session, proof, "session-1"), "a repeated Start");
        assertFalse(AcceptProof.claim(session, proof, "session-2"));
        assertFalse(AcceptProof.claim(session, proof, null));
        assertTrue(AcceptProof.claim(session, proofOfAnAccept(), "session-2"));
    }

    @Test
    public void foundProofIsTheOneOfThisServer() {
        byte[] proof = proofOfAnAccept();
        accounting.addAttribute(Attributes.createAttribute(realDictionary, -1, CLASS,
                "OU=staff;".getBytes()));
        accounting.addAttribute(Attributes.createAttribute(realDictionary, -1, CLASS, proof));
        assertEquals(AcceptProof.find(accounting, session, realmModel, userModel).orElseThrow(),
                proof);
    }

    @Test
    public void proofWithAnotherTimeIsRefused() {
        byte[] proof = proofOfAnAccept();
        proof[11] ^= 1; // the last byte of the time
        assertFalse(accepted(proof));
    }

    @Test
    public void shortenedProofIsRefused() {
        byte[] proof = proofOfAnAccept();
        assertFalse(accepted(Arrays.copyOf(proof, proof.length - 1)));
    }

    @Test
    public void proofIsValidForFiveMinutes() {
        long now = Time.currentTimeSeconds();
        assertTrue(accepted(AcceptProof.issue(session, realmModel, userModel, now - 299)));
        accounting = new AccountingRequest(realDictionary, 2, new byte[16]);
        assertFalse(accepted(AcceptProof.issue(session, realmModel, userModel, now - 301)));
    }

    @Test
    public void proofFromTheFutureIsRefused() {
        assertFalse(accepted(AcceptProof.issue(session, realmModel, userModel,
                Time.currentTimeSeconds() + 600)));
    }

    @Test
    public void proofOfAnotherRealmKeyIsRefused() {
        byte[] proof = proofOfAnAccept();
        KeyWrapper other = new KeyWrapper();
        byte[] key = new byte[64];
        key[0] = 1;
        other.setSecretKey(new SecretKeySpec(key, "HmacSHA512"));
        when(session.keys().getActiveKey(any(), eq(KeyUse.SIG), eq(Algorithm.HS512)))
                .thenReturn(other);
        assertFalse(accepted(proof));
    }

    @Test
    public void proofIsBoundToTheDevice() {
        byte[] proof = proofOfAnAccept();
        device(NasClient.builder("another-device")
                .addresses(List.of(CidrRange.parse("192.0.2.9")))
                .secret("another-device-Secret-0123").build());
        assertFalse(accepted(proof));
    }

    @Test
    public void unknownDeviceHasNoProof() {
        byte[] proof = proofOfAnAccept();
        device(null);
        assertFalse(accepted(proof));
    }

    @Test
    public void deviceWithoutAccountingGetsNoProof() {
        device(NasClient.builder("no-accounting")
                .addresses(List.of(CidrRange.parse("192.0.2.9")))
                .secret("no-accounting-Secret-0123").accounting(false).build());
        RadiusPacket accept = RadiusPackets.create(realDictionary, ACCESS_ACCEPT, 1);
        AcceptProof.addTo(accept, session, realmModel, userModel);
        assertTrue(accept.getAttributes(CLASS).isEmpty());
    }

    @Override
    protected List<? extends Object> resetMock() {
        return null;
    }
}
