package vn.phsms.audit.internal;

import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import vn.phsms.infra.JobsDatabase;

/**
 * J10 audit sealing, every minute (SDS 06 §8, NFR-AUD-01). The batch rule lives in
 * {@code audit.seal_pending()}. The daily chain-head export waits for object storage (PHS-18).
 */
@Component
class AuditSealingJob {

    private final JobsDatabase db;

    AuditSealingJob(JobsDatabase db) {
        this.db = db;
    }

    @Scheduled(cron = "0 * * * * *")
    @SchedulerLock(name = "J10_audit_sealing", lockAtMostFor = "PT5M")
    void run() {
        db.jdbc().sql("select audit.seal_pending()").query().singleRow();
    }
}
