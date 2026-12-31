package com.github.vzakharchenko.radius.password;

import java.util.stream.Stream;
import com.github.vzakharchenko.radius.test.AbstractRadiusTest;
import com.github.vzakharchenko.radius.test.ModelBuilder;
import jakarta.ws.rs.core.MultivaluedHashMap;
import jakarta.ws.rs.core.MultivaluedMap;
import jakarta.ws.rs.core.Response;
import org.keycloak.authentication.InitiatedActionSupport;
import org.keycloak.authentication.RequiredActionContext;
import org.keycloak.credential.CredentialModel;
import org.keycloak.credential.CredentialProvider;
import org.keycloak.forms.login.LoginFormsProvider;
import org.keycloak.http.HttpRequest;
import org.keycloak.models.ModelException;
import org.keycloak.models.PasswordPolicy;
import org.keycloak.sessions.AuthenticationSessionModel;
import org.keycloak.policy.PasswordPolicyManagerProvider;
import org.keycloak.policy.PolicyError;
import org.keycloak.events.Details;
import org.keycloak.events.EventType;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Test;

import java.util.ArrayList;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;
import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertNotNull;
import static org.testng.Assert.assertTrue;

public class UpdateRadiusPasswordTest extends AbstractRadiusTest {
    private final UpdateRadiusPassword updateRadiusPassword =
            new UpdateRadiusPassword();

    @Mock
    private RequiredActionContext context;

    @Mock
    private HttpRequest httpRequest;

    @Mock
    private AuthenticationSessionModel authenticationSessionModel;

    @Mock
    private LoginFormsProvider loginFormsProvider;

    @Mock
    private PasswordPolicy passwordPolicy;

    @Mock
    private IRadiusCredentialProvider iRadiusCredentialProvider;

    @BeforeMethod
    public void beforeMethod() {
        reset(context);
        reset(httpRequest);
        reset(authenticationSessionModel);
        reset(loginFormsProvider);
        reset(passwordPolicy);

        when(context.getSession()).thenReturn(session);
        when(context
                .getEvent())
                .thenReturn(eventBuilder);
        when(context.getHttpRequest()).thenReturn(httpRequest);
        when(context.getUser()).thenReturn(userModel);
        when(context.getRealm()).thenReturn(realmModel);
        MultivaluedMap map = new MultivaluedHashMap();
        map.add("password-new", "1111");
        map.add("password-confirm", "1111");
        when(httpRequest.getDecodedFormParameters()).thenReturn(map);
        when(authenticationSessionModel.getAuthenticatedUser()).thenReturn(userModel);
        when(authenticationSessionModel.getClient()).thenReturn(clientModel);
        when(authenticationSessionModel.getRealm()).thenReturn(realmModel);
        when(context.getAuthenticationSession()).thenReturn(authenticationSessionModel);
        when(context.form()).thenReturn(loginFormsProvider);
        when(loginFormsProvider.setAttribute(anyString(), any())).thenReturn(loginFormsProvider);
        when(loginFormsProvider.setAttribute(anyString(), any())).thenReturn(loginFormsProvider);
        when(loginFormsProvider.setError(any(), any())).thenReturn(loginFormsProvider);
        when(loginFormsProvider.setError(any())).thenReturn(loginFormsProvider);
        when(loginFormsProvider
                .createResponse(any()))
                .thenReturn(Response.accepted().build());
        when(realmModel.getPasswordPolicy()).thenReturn(passwordPolicy);
        when(passwordPolicy.getDaysToExpirePassword()).thenReturn(1);

        when(session.getProvider(eq(CredentialProvider.class), anyString()))
                .thenReturn(iRadiusCredentialProvider);
        when(iRadiusCredentialProvider.getPassword(realmModel, userModel))
                .thenReturn(ModelBuilder.createCredentialModel());
    }

    @Override
    protected List<? extends Object> resetMock() {
        return null;
    }

    @Test
    public void methodTest() {
        updateRadiusPassword.close();
        updateRadiusPassword.init(null);
        updateRadiusPassword.postInit(keycloakSessionFactory);
        assertEquals(updateRadiusPassword.initiatedActionSupport(),
                InitiatedActionSupport.SUPPORTED);
        assertEquals(updateRadiusPassword.getId(), UpdateRadiusPassword.UPDATE_RADIUS_PASSWORD_ID);
        assertEquals(updateRadiusPassword.getDisplayText(), "Update Radius Password");
        assertTrue(updateRadiusPassword.isOneTimeAction());
        assertTrue(updateRadiusPassword.isOneTimeAction());
    }

    @Test
    public void testCreate() {
        assertEquals(updateRadiusPassword
                .create(session), updateRadiusPassword);
    }

    @Test
    public void testProcessActionUpdate() {
        updateRadiusPassword.processAction(context);
        verify(context).success();
        verify(subjectCredentialManager)
                .updateStoredCredential(any(CredentialModel.class));
    }

    /** Keycloak deprecated UPDATE_PASSWORD; a changed credential is UPDATE_CREDENTIAL. */
    @Test
    public void changedPasswordIsReportedAsCredentialUpdate() {
        updateRadiusPassword.processAction(context);

        assertEquals(eventBuilder.getEvent().getType(), EventType.UPDATE_CREDENTIAL);
        assertEquals(eventBuilder.getEvent().getDetails().get(Details.CREDENTIAL_TYPE),
                RadiusCredentialModel.TYPE);
    }


    @Test
    public void testProcessActionCreate() {
        when(subjectCredentialManager
                .getStoredCredentialsByTypeStream(
                        RadiusCredentialModel.TYPE))
                .thenReturn(new ArrayList<CredentialModel>().stream());
        updateRadiusPassword.processAction(context);
        verify(context).success();
        verify(subjectCredentialManager)
                .createStoredCredential(any(CredentialModel.class));
    }

    /** H15: the RADIUS password follows the password policy of the realm. */
    @Test
    public void passwordAgainstThePolicyIsNotStored() {
        PasswordPolicyManagerProvider policyManager =
                session.getProvider(PasswordPolicyManagerProvider.class);
        when(policyManager.validate(realmModel, userModel, "1111"))
                .thenReturn(new PolicyError("invalidPasswordMinLengthMessage", 12));
        updateRadiusPassword.processAction(context);
        verify(context, never()).success();
        verify(context).challenge(any());
        verify(loginFormsProvider).setError("invalidPasswordMinLengthMessage", 12);
        verify(subjectCredentialManager, never())
                .updateStoredCredential(any(CredentialModel.class));
        verify(subjectCredentialManager, never())
                .createStoredCredential(any(CredentialModel.class));
    }

    @Test
    public void storedPasswordIsEncryptedAndDated() {
        updateRadiusPassword.processAction(context);
        ArgumentCaptor<CredentialModel> stored = ArgumentCaptor.forClass(CredentialModel.class);
        verify(subjectCredentialManager).updateStoredCredential(stored.capture());
        assertFalse(stored.getValue().getSecretData().contains("1111"));
        assertNotNull(stored.getValue().getCreatedDate());
    }

    @Test
    public void testProcessActionError() {
        when(subjectCredentialManager
                .getStoredCredentialsByTypeStream(
                        RadiusCredentialModel.TYPE)).thenThrow(new ModelException());
        updateRadiusPassword.processAction(context);
        verify(context).challenge(any());
    }

    @Test
    public void testProcessActionGlobalError() {
        when(subjectCredentialManager
                .getStoredCredentialsByTypeStream(
                        RadiusCredentialModel.TYPE)).thenThrow(new RuntimeException());
        updateRadiusPassword.processAction(context);
        verify(context).challenge(any());
    }

    @Test
    public void testProcessActionEmptyNewPassword() {
        MultivaluedMap map = new MultivaluedHashMap();
        map.add("password-new", "");
        map.add("password-confirm", "1111");
        when(httpRequest.getDecodedFormParameters()).thenReturn(map);
        updateRadiusPassword.processAction(context);
        verify(context).challenge(any());
    }

    @Test
    public void testProcessActionNotEquals() {
        MultivaluedMap map = new MultivaluedHashMap();
        map.add("password-new", "111");
        map.add("password-confirm", "1111");
        when(httpRequest.getDecodedFormParameters()).thenReturn(map);
        updateRadiusPassword.processAction(context);
        verify(context).challenge(any());

    }

    @Test
    public void testProcessActionNotEquals2() {
        MultivaluedMap map = new MultivaluedHashMap();
        map.add("password-new", "111");
        map.add("password-confirm", "1111");
        when(httpRequest.getDecodedFormParameters()).thenReturn(map);
        updateRadiusPassword.processAction(context);
        verify(context).challenge(any());
    }

    @Test
    public void testRequiredActionChallenge() {
        updateRadiusPassword.requiredActionChallenge(context);
        verify(context).challenge(any());
    }

    @Test
    public void evaluateTriggersTestExpiredPassword() {
        updateRadiusPassword.evaluateTriggers(context);
        verify(userModel).addRequiredAction(anyString());
    }

    private void stored(CredentialModel credential) {
        when(subjectCredentialManager
                .getStoredCredentialsByTypeStream(RadiusCredentialModel.TYPE))
                .thenAnswer(i -> Stream.of(credential));
    }

    @Test
    public void evaluateTriggersTestValid() {
        stored(ModelBuilder.createCredentialModel(System.currentTimeMillis()));
        updateRadiusPassword.evaluateTriggers(context);
        verify(userModel, never()).addRequiredAction(anyString());
    }

    @Test
    public void evaluateTriggersTestCreateDateIsNull() {
        stored(ModelBuilder.createCredentialModel(null));
        updateRadiusPassword.evaluateTriggers(context);
        verify(userModel).addRequiredAction(anyString());
    }

    @Test
    public void evaluateTriggersWithoutAStoredPasswordAsksNothing() {
        when(subjectCredentialManager
                .getStoredCredentialsByTypeStream(RadiusCredentialModel.TYPE))
                .thenAnswer(i -> Stream.empty());
        updateRadiusPassword.evaluateTriggers(context);
        verify(userModel, never()).addRequiredAction(anyString());
    }

    /**
     * Only the date is needed. A password that cannot be decrypted (the key was changed or
     * removed) must not break the web login of the user.
     */
    @Test
    public void evaluateTriggersDoesNotDecryptThePassword() {
        stored(ModelBuilder.createCredentialModel(1L,
                "{\"password\":\"enc:v1:bm90IGEgcmVhbCBjaXBoZXJ0ZXh0\"}"));
        updateRadiusPassword.evaluateTriggers(context);
        verify(userModel).addRequiredAction(anyString());
        verify(iRadiusCredentialProvider, never()).getPassword(any(), any());
    }

    /** Without the key no new password can be stored: the user is not asked for one. */
    @Test
    public void evaluateTriggersWithoutTheKeyAsksNothing() {
        configuration.getRadiusSettings().setCredentialKey(null);
        updateRadiusPassword.evaluateTriggers(context);
        verify(userModel, never()).addRequiredAction(anyString());
    }

    /**
     * An action that cannot be completed would keep the user out of every application of the
     * realm. It is skipped, and stays on the user until the key is configured.
     */
    @Test
    public void challengeWithoutTheKeyIsSkipped() {
        configuration.getRadiusSettings().setCredentialKey(null);
        updateRadiusPassword.requiredActionChallenge(context);
        verify(context).ignore();
        verify(context, never()).challenge(any());
    }

    @Test
    public void evaluateTriggersTestNotNeeded() {
        when(passwordPolicy.getDaysToExpirePassword()).thenReturn(-1);
        updateRadiusPassword.evaluateTriggers(context);
        verify(userModel, never()).addRequiredAction(anyString());
    }
}
