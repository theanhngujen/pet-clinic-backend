package vn.phsms.auth.service;

import java.time.Clock;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.jpa.repository.support.JpaRepositoryFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import vn.phsms.auth.entity.RefreshToken;
import vn.phsms.auth.repository.RefreshTokenRepository;
import vn.phsms.shared.JobsDatabase;

/**
 * Deletes refresh tokens once their 30 days are over, every hour. Spent ones stay until then, so using one again is
 * still noticed.
 */
@Component
class RefreshTokenCleanupJob {

    private static final Logger log = LoggerFactory.getLogger(RefreshTokenCleanupJob.class);

    private final RefreshTokenRepository refreshTokens;
    private final TransactionTemplate transaction;
    private final Clock clock;

    RefreshTokenCleanupJob(
            @JobsDatabase JpaRepositoryFactory repositories,
            @JobsDatabase PlatformTransactionManager transactionManager,
            Clock clock) {
        this.refreshTokens = repositories.getRepository(RefreshTokenRepository.class);
        this.transaction = new TransactionTemplate(transactionManager);
        this.clock = clock;
    }

    @Scheduled(initialDelayString = "${phsms.jobs.initial-delay}", fixedRateString = "PT1H")
    @SchedulerLock(name = "delete-expired-refresh-tokens")
    void deleteExpired() {
        transaction.executeWithoutResult(_ -> {
            var deleted = refreshTokens.deleteExpiredBy(RefreshToken.latestExpiryToDelete(clock.instant()));
            log.info("Deleted {} expired refresh tokens", deleted);
        });
    }
}
