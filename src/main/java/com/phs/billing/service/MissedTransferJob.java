package com.phs.billing.service;

import com.phs.billing.payos.PayOsClient;
import com.phs.billing.repository.InvoiceRepository;
import com.phs.billing.repository.PaymentLinkRepository;
import com.phs.customers.CustomersFacade;
import com.phs.shared.JobsDatabase;
import java.time.Clock;
import java.time.Duration;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.jpa.repository.support.JpaRepositoryFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;

/**
 * Finds the bank transfers whose webhook was lost, every 5 minutes, for the Payment Links created in the last 24 hours.
 * An older link is asked about once somebody requests one for its Invoice.
 */
@Component
class MissedTransferJob {

    private static final Duration LOOK_BACK = Duration.ofHours(24);

    private final PaymentLinkService paymentLinks;
    private final Clock clock;

    MissedTransferJob(
            @JobsDatabase JpaRepositoryFactory repositories,
            @JobsDatabase PlatformTransactionManager transactionManager,
            CustomersFacade customers,
            PayOsClient payOs,
            ApplicationEventPublisher events,
            Clock clock) {
        this.paymentLinks = new PaymentLinkService(
                repositories.getRepository(InvoiceRepository.class),
                repositories.getRepository(PaymentLinkRepository.class),
                customers,
                payOs,
                transactionManager,
                events,
                clock);
        this.clock = clock;
    }

    @Scheduled(initialDelayString = "${phs.jobs.initial-delay}", fixedRateString = "PT5M")
    @SchedulerLock(name = "record-missed-transfers")
    void recordMissed() {
        paymentLinks.recordMissedTransfers(clock.instant().minus(LOOK_BACK));
    }
}
