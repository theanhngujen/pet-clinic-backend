package vn.phsms.staff;

import java.util.Optional;
import org.springframework.stereotype.Service;
import vn.phsms.staff.service.StaffService;

/** What other modules may ask of the staff module. */
@Service
public class StaffFacade {

    private final StaffService staff;

    StaffFacade(StaffService staff) {
        this.staff = staff;
    }

    /** The staff member with this username and password, or empty when either is wrong. */
    public Optional<AuthenticatedStaff> authenticate(String username, String password) {
        return staff.authenticate(username, password)
                .map(staffMember -> new AuthenticatedStaff(staffMember.id(), staffMember.role()));
    }
}
