package vn.phsms.reporting;

import org.springframework.test.web.servlet.client.RestTestClient;
import org.springframework.test.web.servlet.client.RestTestClient.ResponseSpec;

/** Requests to the report endpoints that several tests share. */
public final class ReportsApi {

    private ReportsApi() {}

    /** Requests the revenue by {@code DAY} or {@code MONTH} from one date to another, both included. */
    public static ResponseSpec requestRevenue(RestTestClient client, String groupBy, String from, String to) {
        return client.get()
                .uri(uri -> uri.path("/api/v1/reports/revenue")
                        .queryParam("groupBy", groupBy)
                        .queryParam("from", from)
                        .queryParam("to", to)
                        .build())
                .exchange();
    }

    /** Requests how many Visits started from one date to another, both included. */
    public static ResponseSpec requestVisitCounts(RestTestClient client, String from, String to) {
        return client.get()
                .uri(uri -> uri.path("/api/v1/reports/visits")
                        .queryParam("from", from)
                        .queryParam("to", to)
                        .build())
                .exchange();
    }

    /** Requests the Next Due Dates from today to this date, both included. */
    public static ResponseSpec requestNextDueDates(RestTestClient client, String to) {
        return client.get()
                .uri(uri -> uri.path("/api/v1/reports/next-due-dates")
                        .queryParam("to", to)
                        .build())
                .exchange();
    }
}
