package vn.phsms.shared;

import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * What a call to an external service checks first: in its fake, or in the application where tests run the service for
 * real, so that a test fails when a transaction is open.
 */
public final class ExternalCall {

    private ExternalCall() {}

    /** Fails the call while a transaction is open: a slow service would keep its database connection busy. */
    public static void refuseInsideTransaction() {
        if (TransactionSynchronizationManager.isActualTransactionActive()) {
            throw new IllegalStateException("An external service is called while a database transaction is open");
        }
    }
}
