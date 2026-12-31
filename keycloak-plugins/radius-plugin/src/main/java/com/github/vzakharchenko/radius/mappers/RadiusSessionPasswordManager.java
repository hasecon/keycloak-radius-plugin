package com.github.vzakharchenko.radius.mappers;

import com.github.vzakharchenko.radius.RadiusHelper;
import org.apache.commons.lang3.BooleanUtils;
import org.keycloak.common.util.Time;
import org.keycloak.models.UserSessionModel;
import org.keycloak.representations.IDToken;



public final class RadiusSessionPasswordManager implements IRadiusSessionPasswordManager {


    public static final String RADIUS_SESSION_PASSWORD = "RADIUS_SESSION_PASSWORD";
    public static final String RADIUS_SESSION_EXPIRATION = "RADIUS_SESSION_EXPIRATION";
    public static final String RADIUS_SESSION_PASSWORD_TYPE = "RADIUS_SESSION_PASSWORD_TYPE";
    public static final long MAX_LIFETIME_SECONDS = 300L;

    private static final RadiusSessionPasswordManager
            INSTANCE = new RadiusSessionPasswordManager();

    private RadiusSessionPasswordManager() {
    }

    public static IRadiusSessionPasswordManager getInstance() {
        return INSTANCE;
    }

    @Override
    public String getCurrentPassword(UserSessionModel sessionModel) {
        String password = sessionModel.getNote(RADIUS_SESSION_PASSWORD);
        String expiration = sessionModel.getNote(RADIUS_SESSION_EXPIRATION);
        if (expiration != null &&
                Long.parseLong(expiration) > Time.currentTimeSeconds()) {
            return password;
        } else {
            clear(sessionModel);
            return null;
        }
    }

    @Override
    public String password(UserSessionModel sessionModel, IDToken token, Boolean oneTomePassword) {
        String sessionNote = getCurrentPassword(sessionModel);
        if (sessionNote == null) {
            sessionNote = RadiusHelper.generatePassword();
            sessionModel.setNote(RADIUS_SESSION_PASSWORD, sessionNote);
            sessionModel.setNote(RADIUS_SESSION_EXPIRATION, String.valueOf(expiration(token)));
            sessionModel.setNote(RADIUS_SESSION_PASSWORD_TYPE, String.valueOf(BooleanUtils
                    .toBooleanDefaultIfNull(oneTomePassword, true)));
        }
        return sessionNote;
    }

    /**
     * The password lives as long as the token that carries it, and never longer than
     * {@link #MAX_LIFETIME_SECONDS}: it is meant to be used right away.
     */
    private static long expiration(IDToken token) {
        long latest = Time.currentTimeSeconds() + MAX_LIFETIME_SECONDS;
        Long tokenExpiration = token.getExp();
        return tokenExpiration == null || tokenExpiration <= 0
                ? latest : Math.min(tokenExpiration, latest);
    }

    private void clear(UserSessionModel sessionModel) {
        sessionModel.removeNote(RADIUS_SESSION_PASSWORD);
        sessionModel.removeNote(RADIUS_SESSION_EXPIRATION);
    }

    @Override
    public void clearIfExists(UserSessionModel sessionModel, String password) {
        String sessionNote = getCurrentPassword(sessionModel);
        if (RadiusHelper.constantTimeEquals(sessionNote, password) &&
                BooleanUtils.toBooleanDefaultIfNull(
                        BooleanUtils.toBooleanObject(sessionModel
                                .getNote(RADIUS_SESSION_PASSWORD_TYPE)), true)) {
            clear(sessionModel);
        }
    }
}
