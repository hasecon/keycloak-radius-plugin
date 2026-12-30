package com.github.vzakharchenko.radius.radius.handlers.session;

/**
 * How an Access-Request ended, once every check has been made.
 */
public enum AuthOutcome {
    /** Access-Accept is sent. */
    ACCEPTED,
    /** The password or OTP code was wrong, or the code had been used before. */
    WRONG_CREDENTIALS,
    /** The credentials were right, but a rule or the upstream RADIUS server refused. */
    REFUSED
}
