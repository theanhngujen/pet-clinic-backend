package vn.phsms.staff.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import vn.phsms.staff.dto.StaffPassword;

/**
 * On startup, gives the Admin the password from {@code phsms.admin-recovery}, for when theirs is forgotten or somebody
 * else changed it. No other staff member can reset it. Runs after {@link FirstAdminInitializer}, so that there is an
 * Admin. {@link StaffService#recoverAdmin} ignores a password that was used already.
 */
@Component
@Order(2)
class AdminRecovery implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminRecovery.class);

    private final StaffService staff;
    private final String password;

    AdminRecovery(StaffService staff, @Value("${phsms.admin-recovery.password:}") String password) {
        if (!password.isBlank()
                && (password.length() < StaffPassword.MINIMUM_LENGTH
                        || password.length() > StaffPassword.MAXIMUM_LENGTH)) {
            throw new IllegalStateException("phsms.admin-recovery.password must have between "
                    + StaffPassword.MINIMUM_LENGTH + " and " + StaffPassword.MAXIMUM_LENGTH + " characters");
        }
        this.staff = staff;
        this.password = password;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (password.isBlank()) {
            return;
        }
        log.warn("An Admin recovery password is configured; remove it once the Admin has signed in");
        staff.recoverAdmin(password);
    }
}
