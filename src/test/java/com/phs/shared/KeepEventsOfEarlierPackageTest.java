package com.phs.shared;

import static org.assertj.core.api.Assertions.assertThat;

import com.phs.support.DatabaseBeforeMigration;
import com.phs.visits.VisitCompleted;
import java.util.Map;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** Events that waited for their listener when the root package was renamed name its classes, so Modulith finds both. */
class KeepEventsOfEarlierPackageTest {

    private static DatabaseBeforeMigration database;

    @BeforeAll
    static void startDatabase() {
        database = DatabaseBeforeMigration.start("V20270101150000__rename_package_in_event_publication.sql");
    }

    @AfterAll
    static void stopDatabase() {
        database.close();
    }

    @Test
    void waiting_event_names_the_classes_of_the_new_package() throws ReflectiveOperationException {
        // given
        database.jdbc().sql("""
                        insert into events.event_publication (id, listener_id, event_type, serialized_event,
                                                              publication_date, status)
                        values (gen_random_uuid(),
                                'vn.phsms.scheduling.service.VisitCompletedListener.on(vn.phsms.visits.VisitCompleted)',
                                'vn.phsms.visits.VisitCompleted', '{"note":"vn.phsms."}', now(), 'FAILED')
                        """).update();

        // when
        database.migrate();

        // then
        var listener = Class.forName("com.phs.scheduling.service.VisitCompletedListener")
                .getDeclaredMethod("on", VisitCompleted.class);
        var listenerId = "%s.%s(%s)"
                .formatted(listener.getDeclaringClass().getName(), listener.getName(), VisitCompleted.class.getName());
        assertThat(database.jdbc()
                        .sql("select listener_id, event_type, serialized_event from events.event_publication")
                        .query()
                        .singleRow())
                .isEqualTo(Map.of(
                        "listener_id",
                        listenerId,
                        "event_type",
                        VisitCompleted.class.getName(),
                        "serialized_event",
                        "{\"note\":\"vn.phsms.\"}"));
    }
}
