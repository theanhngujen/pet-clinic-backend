package vn.phsms.infra.internal;

import java.time.Clock;
import java.time.ZoneOffset;

import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import vn.phsms.infra.JobsDatabase;

/** J13 technical purge, daily 03:00 Asia/Ho_Chi_Minh (SDS 08 §3). The rules live in {@code infra.run_technical_purge}. */
@Component
class TechnicalPurgeJob {

    private final JobsDatabase db;
    private final Clock clock;

    TechnicalPurgeJob(JobsDatabase db, Clock clock) {
        this.db = db;
        this.clock = clock;
    }

    @Scheduled(cron = "0 0 3 * * *", zone = "Asia/Ho_Chi_Minh")
    @SchedulerLock(name = "J13_technical_purge")
    void run() {
        db.jdbc().sql("select infra.run_technical_purge(?)").param(clock.instant().atOffset(ZoneOffset.UTC)).query().singleRow();
    }
}
