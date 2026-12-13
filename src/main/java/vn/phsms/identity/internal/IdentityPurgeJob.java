package vn.phsms.identity.internal;

import java.time.Clock;
import java.time.ZoneOffset;

import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import vn.phsms.infra.JobsDatabase;

/**
 * The identity part of J13, daily 03:00 Asia/Ho_Chi_Minh (SDS 08 §3): identity cleans its own tables (Q12, Q21).
 * The rules live in {@code iam.purge_expired}.
 */
@Component
class IdentityPurgeJob {

    private final JobsDatabase db;
    private final Clock clock;

    IdentityPurgeJob(JobsDatabase db, Clock clock) {
        this.db = db;
        this.clock = clock;
    }

    @Scheduled(cron = "0 0 3 * * *", zone = "Asia/Ho_Chi_Minh")
    @SchedulerLock(name = "J13_identity_purge")
    void run() {
        db.jdbc().sql("select iam.purge_expired(?)").param(clock.instant().atOffset(ZoneOffset.UTC)).query().singleRow();
    }
}
