package vn.phsms.support.fakes;

import org.springframework.transaction.support.TransactionSynchronizationManager;

/** What every fake of an external service checks first, on each call the application makes to it. */
final class ExternalCall {

    private ExternalCall() {}

    /** Fails the call while a transaction is open: a slow service would keep its database connection busy. */
    static void refuseInsideTransaction() {
        if (TransactionSynchronizationManager.isActualTransactionActive()) {
            throw new IllegalStateException("An external service is called while a database transaction is open");
        }
    }
}
