package vn.phsms.shared.jobs;

import com.zaxxer.hikari.HikariDataSource;
import jakarta.persistence.EntityManagerFactory;
import java.util.Map;
import javax.sql.DataSource;
import net.javacrumbs.shedlock.core.LockProvider;
import net.javacrumbs.shedlock.provider.jdbctemplate.JdbcTemplateLockProvider;
import net.javacrumbs.shedlock.spring.annotation.EnableSchedulerLock;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.jdbc.autoconfigure.DataSourceProperties;
import org.springframework.boot.jpa.EntityManagerFactoryBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.jpa.repository.support.JpaRepositoryFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.orm.jpa.JpaTransactionManager;
import org.springframework.orm.jpa.LocalContainerEntityManagerFactoryBean;
import org.springframework.orm.jpa.SharedEntityManagerCreator;
import org.springframework.orm.jpa.persistenceunit.PersistenceManagedTypes;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.transaction.PlatformTransactionManager;
import vn.phsms.shared.JobsDatabase;

/**
 * Scheduled jobs: their own connection pool under the jobs role ({@code phsms.jobs.datasource}) with JPA on it, and
 * ShedLock with its lock table in Postgres so each job runs on one instance at a time. The beans are not default
 * candidates, so the auto-configured application pool, JPA and transaction manager stay in place; jobs ask for these
 * with {@link JobsDatabase}.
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

    /** The entities of every module on the jobs pool, so a job changes them through the same business methods. */
    @Bean(defaultCandidate = false)
    @JobsDatabase
    LocalContainerEntityManagerFactoryBean jobsEntityManagerFactory(
            EntityManagerFactoryBuilder builder,
            PersistenceManagedTypes entities,
            @JobsDatabase DataSource dataSource) {
        return builder.dataSource(dataSource)
                .managedTypes(entities)
                .persistenceUnit("jobs")
                // The application's own persistence unit validates the same mappings.
                .properties(Map.of("hibernate.hbm2ddl.auto", "none"))
                .build();
    }

    /** For JPA and for the {@code JdbcClient}, which take part in the same transaction. */
    @Bean(defaultCandidate = false)
    @JobsDatabase
    PlatformTransactionManager jobsTransactionManager(@JobsDatabase EntityManagerFactory entityManagerFactory) {
        return new JpaTransactionManager(entityManagerFactory);
    }

    /** Makes the repositories of a module on the jobs pool. They start no transaction themselves: the job does. */
    @Bean(defaultCandidate = false)
    @JobsDatabase
    JpaRepositoryFactory jobsRepositoryFactory(@JobsDatabase EntityManagerFactory entityManagerFactory) {
        return new JpaRepositoryFactory(SharedEntityManagerCreator.createSharedEntityManager(entityManagerFactory));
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
