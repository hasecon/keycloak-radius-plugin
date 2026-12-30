package com.github.vzakharchenko.radius.radius.handlers.session;

public interface IAccountingSessionManager {

    IAccountingSessionManager init();

    IAccountingSessionManager updateContext();

    IAccountingSessionManager manageSession();

    boolean isValidSession();

    /**
     * @return work for after the transaction of the request, or null
     */
    Runnable logout();
}
