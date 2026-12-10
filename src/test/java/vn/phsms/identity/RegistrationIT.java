package vn.phsms.identity;

import static org.assertj.core.api.Assertions.assertThat;
import static vn.phsms.support.Fixtures.PASSWORD;
import static vn.phsms.support.Fixtures.freshPhone;
import static vn.phsms.support.Fixtures.registration;

import java.time.Duration;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import vn.phsms.support.ApiIT;

/** FR-AUTH-001 Register user account. */
@Tag("FR-AUTH-001")
class RegistrationIT extends ApiIT {

    @Test
    void at_fr_auth_001_ac1_unusedPhoneCreatesAccountAndSendsCode() {
        String phone = freshPhone();

        var response = api.post("/auth/register", registration(phone)).conformsTo("register");

        assertThat(response.status()).isEqualTo(201);
        assertThat(response.json().get("channel").asText()).isEqualTo("SMS");
        assertThat(sentCode(phone)).matches("\\d{6}");
    }

    private void registerAndVerify(String phone) {
        String challenge = api.post("/auth/register", registration(phone)).json().get("challengeId").asText();
        assertThat(api.post("/auth/verifications/" + challenge + "/confirm",
                "{\"code\":\"" + sentCode(phone) + "\"}").status()).isEqualTo(204);
    }

    @Test
    void at_fr_auth_001_ac2_phoneOfActiveAccountIsRefusedWithSignInGuidance() {
        String phone = freshPhone();
        registerAndVerify(phone);
        clock.advance(Duration.ofMinutes(2));

        var again = api.post("/auth/register", registration(phone)).conformsTo("register");

        assertThat(again.status()).isEqualTo(409);
        assertThat(again.json().get("code").asText()).isEqualTo("DUPLICATE");
        assertThat(again.json().get("detail").asText()).contains("đăng nhập").contains("khôi phục");
        assertThat(messages.countSentTo(phone)).isEqualTo(1);
    }

    @Test
    void at_fr_auth_001_ac3_privacyNoticeVersionIsRecorded() throws Exception {
        String phone = freshPhone();
        String body = """
                {"displayName":"An","phone":"%s","password":"correct horse battery","privacyNoticeVersion":"2026-11-v3"}
                """.formatted(phone);
        String challenge = api.post("/auth/register", body).json().get("challengeId").asText();

        try (var c = connectAsOwner(); var st = c.prepareStatement("""
                select cr.type, cr.document_version from iam.consent_record cr
                join iam.otp_challenge oc on oc.user_id = cr.user_id where oc.id = ?::uuid
                """)) {
            st.setString(1, challenge);
            var rs = st.executeQuery();
            assertThat(rs.next()).isTrue();
            assertThat(rs.getString(1)).isEqualTo("PRIVACY_NOTICE");
            assertThat(rs.getString(2)).isEqualTo("2026-11-v3");
        }
    }

    @Test
    void at_fr_auth_001_ac1_registeringAPendingPhoneAgainReplacesTheEarlierCode() {
        String phone = freshPhone();
        String first = api.post("/auth/register", registration(phone)).json().get("challengeId").asText();
        String firstCode = sentCode(phone);
        clock.advance(Duration.ofMinutes(1));
        String second = api.post("/auth/register", registration(phone)).json().get("challengeId").asText();
        String secondCode = sentCode(phone);

        var stale = api.post("/auth/verifications/" + first + "/confirm", "{\"code\":\"" + firstCode + "\"}");
        assertThat(stale.status()).isEqualTo(422);
        assertThat(stale.json().get("code").asText()).isEqualTo("OTP_INVALID");
        assertThat(api.post("/auth/verifications/" + second + "/confirm", "{\"code\":\"" + secondCode + "\"}").status())
                .isEqualTo(204);
    }

    @Test
    @Tag("NFR-SEC-01")
    void tc_sec_050_ownerPasswordLengthAndArgon2idStorage() throws Exception {
        for (var length : new int[][] {{7, 400}, {8, 201}, {128, 201}, {129, 400}}) {
            String phone = freshPhone();
            String body = registration(phone).replace(PASSWORD, "p".repeat(length[0]));
            assertThat(api.post("/auth/register", body).conformsTo("register").status())
                    .as("%s characters", length[0]).isEqualTo(length[1]);
        }

        String phone = activeAccount();
        try (var c = connectAsOwner(); var st = c.prepareStatement("""
                select cr.password_hash from iam.credential cr join iam.user_contact uc on uc.user_id = cr.user_id
                where uc.value = ?
                """)) {
            st.setString(1, phone);
            var rs = st.executeQuery();
            assertThat(rs.next()).isTrue();
            assertThat(rs.getString(1)).startsWith("$argon2id$v=19$m=19456,t=2,p=1$").doesNotContain(PASSWORD);
        }
    }

    @Test
    @Tag("BR-DAT-012")
    void tc_br_128_secondAccountCannotVerifyAnAlreadyVerifiedPhone() throws Exception {
        String phone = freshPhone();
        String challenge = api.post("/auth/register", registration(phone)).json().get("challengeId").asText();
        String code = sentCode(phone);
        // U1 holds the phone as verified through another path (e.g. a contact change), after U2 registered.
        try (var owner = connectAsOwner(); var st = owner.prepareStatement("""
                with u as (insert into iam.user_account (id, status, display_name, created_at, updated_at)
                           values (gen_random_uuid(), 'ACTIVE', 'U1', now(), now()) returning id)
                insert into iam.user_contact (id, user_id, type, value, verified_at, "primary", created_at)
                select gen_random_uuid(), u.id, 'PHONE', ?, now(), true, now() from u
                """)) {
            st.setString(1, phone);
            st.executeUpdate();
        }

        var duplicate = api.post("/auth/verifications/" + challenge + "/confirm", "{\"code\":\"" + code + "\"}")
                .conformsTo("confirmVerification");

        assertThat(duplicate.status()).isEqualTo(409);
        assertThat(duplicate.json().get("code").asText()).isEqualTo("DUPLICATE");
    }
}
