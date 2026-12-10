package vn.phsms.infra;

import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * Database access for scheduled jobs through the {@code phsms_jobs} role and its own pool
 * (SDS 03 §2, SDS 08 §3). Never used on request threads.
 */
public interface JobsDatabase {

    JdbcClient jdbc();
}
