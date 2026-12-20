package vn.phsms.shared.jobs;

import java.util.concurrent.TimeUnit;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.modulith.events.FailedEventPublications;
import org.springframework.modulith.events.ResubmissionOptions;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Publishes a domain event again to the listener that failed on it, every minute until the listener succeeds. Listeners
 * therefore accept the same event more than once. An event whose listener was cut off by a stop of the application is
 * published again on the next start instead.
 */
@Component
class FailedEventRetry {

    private final FailedEventPublications failedEvents;

    FailedEventRetry(FailedEventPublications failedEvents) {
        this.failedEvents = failedEvents;
    }

    @Scheduled(initialDelay = 1, fixedDelay = 1, timeUnit = TimeUnit.MINUTES)
    @SchedulerLock(name = "retry-failed-events")
    void retry() {
        failedEvents.resubmit(ResubmissionOptions.defaults());
    }
}
