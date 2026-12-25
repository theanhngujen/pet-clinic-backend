package vn.phsms.visits;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.OffsetDateTime;
import java.util.UUID;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import vn.phsms.support.DatabaseBeforeMigration;

/**
 * The Services that Vaccinations added before the application kept which ones staff added by hand: they cannot be
 * removed from their Visit either.
 */
class KeepServicesOfEarlierVaccinationsTest {

    private static final UUID VETERINARIAN = UUID.randomUUID();
    private static final UUID COLLEAGUE = UUID.randomUUID();

    private static DatabaseBeforeMigration database;

    @BeforeAll
    static void startDatabase() {
        database = DatabaseBeforeMigration.start("V20261225140000__remove_service_performed.sql");
    }

    @AfterAll
    static void stopDatabase() {
        database.close();
    }

    @Test
    void only_the_service_each_vaccination_added_counts_as_not_added_by_hand() {
        // given
        var visitId = insertVisit();
        insertService(visitId, "By hand before", VETERINARIAN, "2026-06-01T02:00:00Z");
        insertVaccination(visitId, "2026-06-01T02:01:00Z");
        insertService(visitId, "By a colleague meanwhile", COLLEAGUE, "2026-06-01T02:01:00.005Z");
        insertService(visitId, "Of the first Vaccination", VETERINARIAN, "2026-06-01T02:01:00.010Z");
        insertVaccination(visitId, "2026-06-01T02:02:00Z");
        insertService(visitId, "Of the second Vaccination", VETERINARIAN, "2026-06-01T02:02:00.010Z");
        insertService(visitId, "By hand after", VETERINARIAN, "2026-06-01T02:03:00Z");
        insertService(insertVisit(), "At another Visit", VETERINARIAN, "2026-06-01T02:01:00.001Z");

        // when
        database.migrate();

        // then
        var notByHand = database.jdbc()
                .sql("select service_name from visits.service_performed where not added_by_hand")
                .query(String.class)
                .list();
        assertThat(notByHand).containsExactlyInAnyOrder("Of the first Vaccination", "Of the second Vaccination");
    }

    private static UUID insertVisit() {
        var id = UUID.randomUUID();
        database.jdbc().sql("""
                        insert into visits.visit (id, version, customer_id, pet_id, clinic_id, veterinarian_id,
                                                  emergency, state, started_at)
                        values (?, 0, gen_random_uuid(), gen_random_uuid(), gen_random_uuid(), ?, false, 'OPEN',
                                '2026-06-01T01:00:00Z')
                        """).params(id, VETERINARIAN).update();
        return id;
    }

    private static void insertService(UUID visitId, String name, UUID addedBy, String addedAt) {
        database.jdbc()
                .sql("""
                        insert into visits.service_performed (id, version, visit_id, service_id, service_name,
                                                              list_price, price, priced_by_weight, added_by, added_at)
                        values (gen_random_uuid(), 0, ?, gen_random_uuid(), ?, 150000, 150000, false, ?, ?)
                        """)
                .params(visitId, name, addedBy, OffsetDateTime.parse(addedAt))
                .update();
    }

    private static void insertVaccination(UUID visitId, String vaccinatedAt) {
        database.jdbc()
                .sql("""
                        insert into visits.vaccination (id, visit_id, pet_id, vaccine_id, vaccine_name, vaccinated_by,
                                                        vaccinated_at, next_due_date)
                        values (gen_random_uuid(), ?, gen_random_uuid(), gen_random_uuid(), 'Rabies', ?, ?,
                                '2027-06-01')
                        """)
                .params(visitId, VETERINARIAN, OffsetDateTime.parse(vaccinatedAt))
                .update();
    }
}
