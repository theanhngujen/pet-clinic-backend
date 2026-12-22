package vn.phsms.shared;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import org.springframework.beans.factory.annotation.Qualifier;

/**
 * Selects the jobs connection pool, which runs as the jobs database role. Scheduled jobs that read or change records
 * inject their transaction manager and their {@code JpaRepositoryFactory} or {@code JdbcClient} with this qualifier
 * instead of using the application pool.
 */
@Target({ElementType.FIELD, ElementType.PARAMETER, ElementType.METHOD, ElementType.TYPE})
@Retention(RetentionPolicy.RUNTIME)
@Documented
@Qualifier
public @interface JobsDatabase {}
