package com.github.vzakharchenko.radius.test;

import com.github.vzakharchenko.radius.password.CredentialCipher;
import com.github.vzakharchenko.radius.models.CidrRange;
import com.github.vzakharchenko.radius.models.CoASettings;
import com.github.vzakharchenko.radius.models.NasClient;
import com.github.vzakharchenko.radius.models.RadSecSettings;
import com.github.vzakharchenko.radius.models.RadiusServerSettings;
import com.github.vzakharchenko.radius.models.RadiusUpstream;
import com.github.vzakharchenko.radius.password.RadiusCredentialModel;
import com.github.vzakharchenko.radius.radius.handlers.protocols.ProtocolType;
import org.keycloak.credential.CredentialModel;

import java.util.EnumSet;
import java.util.List;

public class ModelBuilder {

    public static final String SHARED = "shared";
    public static final String IP = "123.123.123.123";
    public static final String IP_SECRET = "ip_secret";
    public static final String UPSTREAM = "test-upstream";
    /** A key for tests only: 32 zero bytes. */
    public static final String CREDENTIAL_KEY = "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=";
    public static final String UPSTREAM_SECRET = "upstream-secret-0123456789";

    public static RadiusServerSettings createRadiusOtpServerSettings() {
        RadiusServerSettings radiusServerSettings = createRadiusServerSettings();
        radiusServerSettings.addOtpWithoutPassword(ProtocolType.CHAP);
        radiusServerSettings.addOtpWithoutPassword(ProtocolType.MSCHAPV2);
        radiusServerSettings.addOtpWithoutPassword(ProtocolType.PAP);
        return radiusServerSettings;
    }

    public static RadiusServerSettings createRadiusServerSettings() {
        RadiusServerSettings radiusServerSettings = new RadiusServerSettings();
        radiusServerSettings.setNasClients(List.of(ipClient(), anyClient(SHARED)));
        radiusServerSettings.setUpstreams(List.of(upstream()));
        radiusServerSettings.setUseUdpRadius(true);
        radiusServerSettings.setExternalDictionary("");
        radiusServerSettings.setRadSecSettings(new RadSecSettings());
        radiusServerSettings.setAccountPort(9813);
        radiusServerSettings.setAuthPort(9812);
        CoASettings coASettings = new CoASettings();
        coASettings.setCoaPort(1700);
        coASettings.setUseCoAPackage(true);
        radiusServerSettings.setCoASettings(coASettings);
        radiusServerSettings.setCredentialKey(CredentialCipher.key(CREDENTIAL_KEY, null));
        return radiusServerSettings;
    }

    /** The upstream RADIUS server {@link #UPSTREAM}, on the loopback address. */
    public static RadiusUpstream upstream() {
        return RadiusUpstream.builder(UPSTREAM, CidrRange.address("127.0.0.1"))
                .authPort(11812).accountingPort(11813).secret(UPSTREAM_SECRET).build();
    }

    /** The client that is configured for exactly {@link #IP}. */
    public static NasClient ipClient() {
        return NasClient.builder("ip-client")
                .addresses(List.of(CidrRange.parse(IP))).secret(IP_SECRET)
                .realms(List.of(NasClient.ANY_REALM))
                .protocols(EnumSet.allOf(ProtocolType.class)).build();
    }

    /** A client that covers every address and may use every protocol, as before 2.0. */
    public static NasClient anyClient(String secret) {
        return NasClient.builder("any-client")
                .addresses(List.of(CidrRange.parse("0.0.0.0/0"), CidrRange.parse("::/0")))
                .secret(secret).realms(List.of(NasClient.ANY_REALM))
                .protocols(EnumSet.allOf(ProtocolType.class))
                .requireMessageAuthenticator(false).build();
    }

    public static CredentialModel createCredentialModel() {
        return createCredentialModel(123L);
    }

    public static CredentialModel createCredentialModel(Long createDate) {
        return createCredentialModel(createDate,
                "{\"password\":\"secret\"}");
    }


    public static CredentialModel createCredentialModel(Long createDate,
                                                        String secret) {
        CredentialModel credentialModel = new CredentialModel();
        credentialModel.setCreatedDate(createDate);
        credentialModel.setType(RadiusCredentialModel.TYPE);
        credentialModel.setId("id");
        credentialModel.setSecretData(secret);
        credentialModel.setCredentialData("{}");
        return credentialModel;
    }
}
