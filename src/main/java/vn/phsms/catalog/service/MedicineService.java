package vn.phsms.catalog.service;

import java.time.Clock;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.phsms.catalog.entity.Medicine;
import vn.phsms.catalog.repository.MedicineRepository;
import vn.phsms.shared.DomainException;

@Service
public class MedicineService {

    private final MedicineRepository medicines;
    private final Clock clock;

    MedicineService(MedicineRepository medicines, Clock clock) {
        this.medicines = medicines;
        this.clock = clock;
    }

    @Transactional
    public Medicine create(String name, long price) {
        return medicines.save(Medicine.create(name, price, clock.instant()));
    }

    /** Every Medicine, active or not, ordered by name. */
    @Transactional(readOnly = true)
    public List<Medicine> list() {
        return medicines.findAllByOrderByNameAscIdAsc();
    }

    /** The Medicine with this id; fails with medicine-not-found when there is none. */
    @Transactional(readOnly = true)
    public Medicine get(UUID id) {
        return medicines.findById(id).orElseThrow(() -> notFound(id));
    }

    /** Edits the Medicine, if {@code expectedVersion} is still its version. */
    @Transactional
    public Medicine edit(UUID id, String name, long price, long expectedVersion) {
        var medicine = get(id);
        medicine.edit(name, price, expectedVersion);
        // Flushed now, so the returned Medicine carries its new version.
        return medicines.saveAndFlush(medicine);
    }

    @Transactional
    public Medicine deactivate(UUID id) {
        var medicine = get(id);
        medicine.deactivate();
        return medicines.saveAndFlush(medicine);
    }

    private static DomainException notFound(UUID id) {
        return new DomainException("medicine-not-found", HttpStatus.NOT_FOUND, "No Medicine has the id " + id);
    }
}
