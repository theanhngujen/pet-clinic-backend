package vn.phsms.visits.repository;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import vn.phsms.visits.DueVaccination;
import vn.phsms.visits.entity.Vaccination;

public interface VaccinationRepository extends JpaRepository<Vaccination, UUID> {

    /** The Vaccination Record of this Pet at every Clinic, latest first. */
    List<Vaccination> findByPetIdOrderByVaccinatedAtDescIdDesc(UUID petId);

    /**
     * The Vaccinations of every Clinic whose Next Due Date is from {@code from} to {@code to}, earliest due first,
     * except those superseded by a later Vaccination of the same Vaccine. Two at the same instant are ordered by id, as
     * in {@link #findByPetIdOrderByVaccinatedAtDescIdDesc}. The Next Due Date report of the reporting module reads the
     * table by the same rule.
     */
    @Query("""
            select new vn.phsms.visits.DueVaccination(
                vaccination.id, visit.clinicId, visit.customerId, vaccination.petId, vaccination.vaccineName,
                vaccination.nextDueDate)
            from Vaccination vaccination join Visit visit on visit.id = vaccination.visitId
            where vaccination.nextDueDate between :from and :to
              and not exists (
                select later.id from Vaccination later
                where later.petId = vaccination.petId
                  and later.vaccineId = vaccination.vaccineId
                  and (later.vaccinatedAt > vaccination.vaccinatedAt
                    or later.vaccinatedAt = vaccination.vaccinatedAt and later.id > vaccination.id))
            order by vaccination.nextDueDate, vaccination.id
            """)
    List<DueVaccination> findDueWithin(LocalDate from, LocalDate to);
}
