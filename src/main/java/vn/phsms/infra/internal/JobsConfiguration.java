package vn.phsms.infra.internal;

import javax.sql.DataSource;

import com.zaxxer.hikari.HikariDataSource;

import net.javacrumbs.shedlock.core.LockProvider;
import net.javacrumbs.shedlock.provider.jdbctemplate.JdbcTemplateLockProvider;
import net.javacrumbs.shedlock.spring.annotation.EnableSchedulerLock;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.EnableScheduling;

import vn.phsms.infra.JobsDatabase;

/** Jobs pool as {@code phsms_jobs}, ShedLock on it (ADR-008). Not a default candidate: requests use the app pool. */
@Configuration(proxyBeanMethods = false)
class JobsConfiguration {

    @Bean(defaultCandidate = false)
    @Qualifier("jobs")
    HikariDataSource jobsDataSource(@Value("${spring.datasource.url}") String url,
                                    @Value("${phsms.jobs.datasource.username}") String username,
                                    @Value("${phsms.jobs.datasource.password}") String password) {
        HikariDataSource ds = new HikariDataSource();
        ds.setPoolName("phsms-jobs");
        ds.setJdbcUrl(url);
        ds.setUsername(username);
        ds.setPassword(password);
        ds.setMaximumPoolSize(4);
        return ds;
    }

    @Bean
    JobsDatabase jobsDatabase(@Qualifier("jobs") DataSource jobs) {
        JdbcClient client = JdbcClient.create(jobs);
        return () -> client;
    }

    /** Scheduling can be switched off (tests run the job SQL directly). */
    @Configuration(proxyBeanMethods = false)
    @ConditionalOnProperty(name = "phsms.jobs.enabled", havingValue = "true", matchIfMissing = true)
    @EnableScheduling
    @EnableSchedulerLock(defaultLockAtMostFor = "PT10M")
    static class Scheduling {

        @Bean
        LockProvider lockProvider(@Qualifier("jobs") DataSource jobs) {
            return new JdbcTemplateLockProvider(JdbcTemplateLockProvider.Configuration.builder()
                    .withJdbcTemplate(new JdbcTemplate(jobs))
                    .withTableName("infra.shedlock")
                    .usingDbTime()
                    .build());
        }
    }
}
