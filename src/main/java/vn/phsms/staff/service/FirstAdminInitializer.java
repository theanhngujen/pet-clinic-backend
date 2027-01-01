package vn.phsms.staff.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * On startup, creates the first Admin from {@code phsms.first-admin} if no Admin exists yet. Once an Admin exists the
 * configuration has no effect and can be removed.
 */
@Component
@Order(1)
class FirstAdminInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(FirstAdminInitializer.class);

    private final StaffService staff;
    private final String username;
    private final String password;

    FirstAdminInitializer(
            StaffService staff,
            @Value("${phsms.first-admin.username:}") String username,
            @Value("${phsms.first-admin.password:}") String password) {
        if (username.isBlank() != password.isBlank()) {
            throw new IllegalStateException(
                    "Set both phsms.first-admin.username and phsms.first-admin.password, or neither");
        }
        this.staff = staff;
        this.username = username;
        this.password = password;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (username.isBlank()) {
            log.info("No first-Admin configuration");
            return;
        }
        staff.createFirstAdminUnlessOneExists(username, password);
    }
}
