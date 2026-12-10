package vn.phsms.support;

import java.util.concurrent.atomic.AtomicInteger;

/** Request bodies shared by the API tests. */
public final class Fixtures {

    private static final AtomicInteger SEQ = new AtomicInteger(100_000);

    private Fixtures() {
    }

    /** A phone number no other test uses: +8490 followed by 8 digits. */
    public static String freshPhone() {
        return "+8490" + SEQ.incrementAndGet() + "11";
    }

    /** Password of every account {@link #registration} creates. */
    public static final String PASSWORD = "correct horse battery";

    public static String registration(String phone) {
        return """
                {"displayName":"Nguyễn Thị Hồng","phone":"%s","password":"%s","privacyNoticeVersion":"2026-11"}
                """.formatted(phone, PASSWORD).strip();
    }

    public static String login(String identifier, String password) {
        return """
                {"identifier":"%s","password":"%s"}
                """.formatted(identifier, password).strip();
    }
}
