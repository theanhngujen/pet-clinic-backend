package vn.phsms.shared.jobs;

import com.zaxxer.hikari.HikariDataSource;
import javax.sql.DataSource;
import net.javacrumbs.shedlock.core.LockProvider;
import net.javacrumbs.shedlock.provider.jdbctemplate.JdbcTemplateLockProvider;
import net.javacrumbs.shedlock.spring.annotation.EnableSchedulerLock;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.jdbc.autoconfigure.DataSourceProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.transaction.PlatformTransactionManager;
import vn.phsms.shared.JobsDatabase;

/**
 * Scheduled jobs: their own connection pool under the jobs role ({@code phsms.jobs.datasource}), and ShedLock with its
 * lock table in Postgres so each job runs on one instance at a time. The beans are not default candidates, so the
 * auto-configured application pool, JPA and transaction manager stay in place; jobs ask for these with
 * {@link JobsDatabase}.
 */
@Configuration(proxyBeanMethods = false)
@EnableScheduling
@EnableSchedulerLock(defaultLockAtMostFor = "PT10M")
class JobsConfiguration {

    @Bean(defaultCandidate = false)
    @JobsDatabase
    @ConfigurationProperties("phsms.jobs.datasource")
    DataSourceProperties jobsDataSourceProperties() {
        return new DataSourceProperties();
    }

    @Bean(defaultCandidate = false)
    @JobsDatabase
    @ConfigurationProperties("phsms.jobs.datasource.hikari")
    HikariDataSource jobsDataSource(@JobsDatabase DataSourceProperties properties) {
        return properties
                .initializeDataSourceBuilder()
                .type(HikariDataSource.class)
                .build();
    }

    @Bean(defaultCandidate = false)
    @JobsDatabase
    JdbcClient jobsJdbcClient(@JobsDatabase DataSource dataSource) {
        return JdbcClient.create(dataSource);
    }

    @Bean(defaultCandidate = false)
    @JobsDatabase
    PlatformTransactionManager jobsTransactionManager(@JobsDatabase DataSource dataSource) {
        return new DataSourceTransactionManager(dataSource);
    }

    @Bean
    LockProvider lockProvider(@JobsDatabase DataSource dataSource) {
        return new JdbcTemplateLockProvider(JdbcTemplateLockProvider.Configuration.builder()
                .withJdbcTemplate(new JdbcTemplate(dataSource))
                .withTableName("jobs.shedlock")
                .usingDbTime()
                .build());
    }
}
