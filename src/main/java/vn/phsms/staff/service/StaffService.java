package vn.phsms.staff.service;

import java.time.Clock;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.phsms.shared.Role;
import vn.phsms.staff.entity.StaffMember;
import vn.phsms.staff.repository.StaffMemberRepository;

@Service
public class StaffService {

    private static final Logger log = LoggerFactory.getLogger(StaffService.class);

    private final StaffMemberRepository staffMembers;
    private final PasswordEncoder passwordEncoder;
    private final Clock clock;
    /** Checked when the username is unknown, so a wrong username takes as long as a wrong password. */
    private final String unknownUsernameHash;

    StaffService(StaffMemberRepository staffMembers, PasswordEncoder passwordEncoder, Clock clock) {
        this.staffMembers = staffMembers;
        this.passwordEncoder = passwordEncoder;
        this.clock = clock;
        this.unknownUsernameHash = passwordEncoder.encode(UUID.randomUUID().toString());
    }

    @Transactional(readOnly = true)
    public Optional<StaffMember> authenticate(String username, String password) {
        var staffMember = staffMembers.findByUsername(StaffMember.normalizeUsername(username));
        if (staffMember.isEmpty()) {
            passwordEncoder.matches(password, unknownUsernameHash);
            return Optional.empty();
        }
        return staffMember.filter(found -> found.passwordMatches(password, passwordEncoder));
    }

    @Transactional(readOnly = true)
    public Optional<StaffMember> findById(UUID id) {
        return staffMembers.findById(id);
    }

    /** Creates the first Admin, unless an Admin already exists. */
    @Transactional
    public void createFirstAdminUnlessOneExists(String username, String password) {
        if (staffMembers.existsByRole(Role.ADMIN)) {
            log.info("An Admin already exists; the first-Admin configuration is ignored");
            return;
        }
        var admin = staffMembers.save(StaffMember.admin(username, password, passwordEncoder, clock.instant()));
        log.info("Created the first Admin {}", admin.id());
    }
}
