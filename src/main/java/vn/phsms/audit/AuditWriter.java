package vn.phsms.audit;

import java.time.Clock;
import java.time.ZoneOffset;
import java.util.UUID;

import org.slf4j.MDC;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import vn.phsms.shared.Ids;
import vn.phsms.shared.web.RequestIdFilter;

/** Appends an audit event in the caller's transaction (SDS 02 published API, BR-DAT-002, SDS 06 §8). */
@Component
public class AuditWriter {

    public enum Outcome { SUCCESS, DENIED, FAILURE }

    /**
     * One audit event. {@code reason} carries the error code of a failure; {@code ipHash} is the keyed hash
     * of the client address, never the address itself.
     */
    public record AuditEntry(UUID actorUserId, String action, String targetType, UUID targetId, Outcome outcome,
                             String reason, String ipHash) {

        public static AuditEntry success(UUID actor, String action, String targetType, UUID targetId, String ipHash) {
            return new AuditEntry(actor, action, targetType, targetId, Outcome.SUCCESS, null, ipHash);
        }

        public static AuditEntry failure(UUID actor, String action, String targetType, UUID targetId, String reason,
                                         String ipHash) {
            return new AuditEntry(actor, action, targetType, targetId, Outcome.FAILURE, reason, ipHash);
        }
    }

    private final JdbcClient jdbc;
    private final Clock clock;

    AuditWriter(JdbcClient jdbc, Clock clock) {
        this.jdbc = jdbc;
        this.clock = clock;
    }

    /** Must run inside the transaction of the change it records. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void record(AuditEntry entry) {
        String requestId = MDC.get(RequestIdFilter.MDC_KEY);
        jdbc.sql("""
                insert into audit.audit_event (id, occurred_at, actor_user_id, action, target_type, target_id, outcome,
                                               reason, request_id, ip_hash)
                values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """).params(Ids.newId(clock), clock.instant().atOffset(ZoneOffset.UTC), entry.actorUserId(),
                        entry.action(), entry.targetType(), entry.targetId(), entry.outcome().name(), entry.reason(),
                        requestId == null ? "system" : requestId, entry.ipHash())
                .update();
    }
}
