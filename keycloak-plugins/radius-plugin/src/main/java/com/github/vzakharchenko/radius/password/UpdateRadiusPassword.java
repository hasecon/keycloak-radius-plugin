package com.github.vzakharchenko.radius.password;

import org.keycloak.policy.PolicyError;
import org.keycloak.policy.PasswordPolicyManagerProvider;
import org.jboss.logging.Logger;
import org.keycloak.Config;
import org.keycloak.authentication.InitiatedActionSupport;
import org.keycloak.authentication.RequiredActionContext;
import org.keycloak.authentication.RequiredActionFactory;
import org.keycloak.authentication.RequiredActionProvider;
import org.keycloak.common.util.Time;
import org.keycloak.credential.CredentialModel;
import org.keycloak.credential.CredentialProvider;
import org.keycloak.events.Details;
import org.keycloak.events.Errors;
import org.keycloak.events.EventBuilder;
import org.keycloak.events.EventType;
import org.keycloak.models.KeycloakSession;
import org.keycloak.models.KeycloakSessionFactory;
import org.keycloak.models.ModelException;
import org.keycloak.models.UserModel;
import org.keycloak.services.validation.Validation;

import jakarta.ws.rs.core.MultivaluedMap;
import jakarta.ws.rs.core.Response;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

import static org.keycloak.events.Errors.PASSWORD_CONFIRM_ERROR;
import static org.keycloak.events.Errors.PASSWORD_MISSING;
import static org.keycloak.services.messages.Messages.MISSING_PASSWORD;
import static org.keycloak.services.messages.Messages.NOTMATCH_PASSWORD;


public class UpdateRadiusPassword implements RequiredActionProvider,
        RequiredActionFactory {
    public static final String UPDATE_RADIUS_PASSWORD_ID = "UPDATE_RADIUS_PASSWORD";
    public static final String USERNAME = "username";
    public static final String RADIUS_UPDATE_PASSWORD = UPDATE_RADIUS_PASSWORD_ID;
    public static final String UPDATE_PASSWORD_ERROR = "UPDATE_PASSWORD_ERROR";
    private static final Logger LOGGER = Logger.getLogger(UpdateRadiusPassword.class);

    @Override
    public InitiatedActionSupport initiatedActionSupport() {
        return InitiatedActionSupport.SUPPORTED;
    }

    protected IRadiusCredentialProvider getProvider(RequiredActionContext context) {
        return
                (IRadiusCredentialProvider) context.getSession()
                        .getProvider(CredentialProvider.class,
                                RadiusCredentialProviderFactory.RADIUS_PROVIDER_ID);
    }

    /**
     * Makes the user choose a new RADIUS password at a web login when the old one is older
     * than the realm allows. Only the date of the stored password is read: the password stays
     * encrypted, so a missing or changed key cannot break the web login here.
     */
    @Override
    public void evaluateTriggers(RequiredActionContext context) {
        int daysToExpirePassword = context.getRealm().getPasswordPolicy()
                .getDaysToExpirePassword();
        if (daysToExpirePassword == -1 || !RadiusCredentialModel.canStore()) {
            // without the key no new password can be stored: do not ask for one
            return;
        }
        boolean tooOld = context.getUser().credentialManager()
                .getStoredCredentialsByTypeStream(RadiusCredentialModel.TYPE).limit(1)
                .anyMatch(stored -> isTooOld(stored, daysToExpirePassword));
        if (tooOld) {
            context.getUser().addRequiredAction(getId());
            LOGGER.debug("User is required to update the RADIUS password");
        }
    }

    private static boolean isTooOld(CredentialModel stored, int daysToExpirePassword) {
        Long created = stored.getCreatedDate();
        return created == null || Time.currentTimeMillis() - created
                > TimeUnit.DAYS.toMillis(daysToExpirePassword);
    }

    @Override
    public void requiredActionChallenge(RequiredActionContext context) {
        if (!RadiusCredentialModel.canStore()) {
            // the action cannot be completed; asking anyway would keep the user out of every
            // application of the realm
            LOGGER.warnf("\"Update Radius Password\" is skipped for user %s: radius.config "
                    + "has no key for RADIUS passwords (\"credentialEncryptionKey\" or "
                    + "RADIUS_CREDENTIAL_KEY), so none can be stored",
                    context.getUser().getUsername());
            context.ignore();
            return;
        }
        Response challenge = context.form()
                .setAttribute(USERNAME, context.getAuthenticationSession()
                        .getAuthenticatedUser().getUsername())
                .createResponse(UserModel.RequiredAction.UPDATE_PASSWORD);
        context.challenge(challenge);
    }

    protected EventBuilder createEvent(RequiredActionContext context,
                                       EventBuilder event) {
        return event.clone().event(EventType.UPDATE_CREDENTIAL_ERROR)
                .client(context.getAuthenticationSession().getClient())
                .user(context.getAuthenticationSession().getAuthenticatedUser())
                .detail(
                        UPDATE_PASSWORD_ERROR,
                        "Update Radius Server password error");
    }

    protected void commonResponse(RequiredActionContext context,
                                  EventBuilder errorEvent,
                                  String message,
                                  String eventMessage) {
        Response challenge = context.form()
                .setAttribute(USERNAME, context.getAuthenticationSession()
                        .getAuthenticatedUser().getUsername())
                .setError(message)
                .createResponse(UserModel.RequiredAction.UPDATE_PASSWORD);
        context.challenge(challenge);
        errorEvent.error(eventMessage);
    }

    protected void success(RequiredActionContext context,
                           String passwordNew) {
        UserModel user = context.getUser();
        PolicyError refused = context.getSession()
                .getProvider(PasswordPolicyManagerProvider.class)
                .validate(context.getRealm(), user, passwordNew);
        if (refused != null) {
            throw new ModelException(refused.getMessage(), refused.getParameters());
        }
        List<CredentialModel> credentials = user.credentialManager()
                .getStoredCredentialsByTypeStream(
                        RadiusCredentialModel.TYPE).collect(Collectors.toList());
        RadiusCredentialModel credentialModel = RadiusCredentialModel
                .createFromValues(passwordNew, user.getId());
        if (credentials.isEmpty()) {
            user.credentialManager()
                    .createStoredCredential(
                            credentialModel);
        } else {
            user.credentialManager()
                    .updateStoredCredential(
                            credentialModel);
        }
        context.success();
    }

    protected void exceptionHandler(EventBuilder errorEvent,
                                    RequiredActionContext context,
                                    Exception e) {
        Object[] parameters = (e instanceof ModelException me) ?
                me.getParameters() :
                new Object[0];
        errorEvent.detail(Details.REASON, e.getMessage()).error(Errors.PASSWORD_REJECTED);
        Response challenge = context.form()
                .setAttribute(USERNAME, context
                        .getAuthenticationSession().getAuthenticatedUser().getUsername())
                .setError(e.getMessage(), parameters)
                .createResponse(UserModel.RequiredAction.UPDATE_PASSWORD);
        context.challenge(challenge);
    }


    @Override
    public void processAction(RequiredActionContext context) {
        EventBuilder event = context.getEvent();
        MultivaluedMap<String, String> formData = context.getHttpRequest()
                .getDecodedFormParameters();
        event.event(EventType.UPDATE_CREDENTIAL);
        event.detail(Details.CREDENTIAL_TYPE, RadiusCredentialModel.TYPE);
        event.detail(
                RADIUS_UPDATE_PASSWORD,
                "Update Radius Server password");
        String passwordNew = formData.getFirst("password-new");
        String passwordConfirm = formData.getFirst("password-confirm");
        EventBuilder errorEvent = createEvent(context, event);
        if (Validation.isBlank(passwordNew)) {
            commonResponse(context, errorEvent, MISSING_PASSWORD, PASSWORD_MISSING);
        } else if (!passwordNew.equals(passwordConfirm)) {
            commonResponse(context, errorEvent, NOTMATCH_PASSWORD, PASSWORD_CONFIRM_ERROR);
        } else {
            try {
                success(context, passwordNew);
            } catch (Exception ape) {
                exceptionHandler(errorEvent, context, ape);
            }
        }
    }

    @Override
    public void close() {

    }

    @Override
    public RequiredActionProvider create(KeycloakSession session) {
        return this;
    }

    @Override
    public void init(Config.Scope config) {

    }

    @Override
    public void postInit(KeycloakSessionFactory factory) {

    }

    @Override
    public String getDisplayText() {
        return "Update Radius Password";
    }


    @Override
    public String getId() {
        return UPDATE_RADIUS_PASSWORD_ID;
    }

    @Override
    public boolean isOneTimeAction() {
        return true;
    }
}
