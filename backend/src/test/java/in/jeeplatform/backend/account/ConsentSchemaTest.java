package in.jeeplatform.backend.account;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import in.jeeplatform.backend.PostgresTestConfiguration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;

@SpringBootTest(properties = {
        "ADMIN_EMAIL=admin@example.com", "ADMIN_PASSWORD=synthetic-test-password", "ADMIN_DISPLAY_NAME=Test Admin"})
@Import(PostgresTestConfiguration.class)
class ConsentSchemaTest {

    @Autowired
    private JdbcTemplate jdbc;

    private Long studentId;

    @BeforeEach
    void setUp() {
        jdbc.update("delete from consents");
        jdbc.update("delete from consent_requests");
        jdbc.update("insert into consent_notices (version, text) values ('v1', 'Notice') on conflict do nothing");
        String email = "kid" + System.nanoTime() + "@example.com";
        jdbc.update("insert into accounts (role, email, password_hash, display_name) values ('STUDENT', ?, 'x', 'S')", email);
        studentId = jdbc.queryForObject("select id from accounts where email = ?", Long.class, email);
        jdbc.update("""
                insert into students (account_id, target_exam, target_year, parent_name, parent_email)
                values (?, 'MAIN', 2027, 'P', 'p@example.com')
                """, studentId);
        jdbc.update("""
                insert into consents (student_id, parent_name, notice_version, method, ip_hash)
                values (?, 'Parent', 'v1', 'EMAIL_LINK', 'abc')
                """, studentId);
    }

    @Test
    void consentKeepsWhoWhenNoticeVersionAndMethod() {
        var row = jdbc.queryForMap("select * from consents where student_id = ?", studentId);
        assertThat(row.get("parent_name")).isEqualTo("Parent");
        assertThat(row.get("notice_version")).isEqualTo("v1");
        assertThat(row.get("method")).isEqualTo("EMAIL_LINK");
        assertThat(row.get("consented_at")).isNotNull();
    }

    @Test
    void updatingConsentedAtIsRefused() {
        assertThatThrownBy(() -> jdbc.update(
                "update consents set consented_at = now() - interval '1 day' where student_id = ?", studentId))
                .hasMessageContaining("append only");
    }

    @Test
    void withdrawalCanBeRecordedOnceOnly() {
        jdbc.update("update consents set withdrawn_at = now(), updated_at = now() where student_id = ?", studentId);
        assertThatThrownBy(() -> jdbc.update(
                "update consents set withdrawn_at = null where student_id = ?", studentId))
                .hasMessageContaining("append only");
    }

    @Test
    void unknownNoticeVersionAndMethodAreRejected() {
        assertThatThrownBy(() -> jdbc.update("""
                insert into consents (student_id, parent_name, notice_version, method)
                values (?, 'P', 'v9', 'EMAIL_LINK')""", studentId)).isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbc.update("""
                insert into consents (student_id, parent_name, notice_version, method)
                values (?, 'P', 'v1', 'PAPER')""", studentId)).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void otherConsentColumnsCannotBeChanged() {
        assertThatThrownBy(() -> jdbc.update("update consents set parent_name = 'Other' where student_id = ?", studentId))
                .hasMessageContaining("append only");
    }

    @Test
    void publishedNoticeCannotBeEdited() {
        assertThatThrownBy(() -> jdbc.update("update consent_notices set text = 'Changed' where version = 'v1'"))
                .hasMessageContaining("publish a new version");
    }

    @Test
    void consentRequestMustExpireAfterItIsSent() {
        assertThatThrownBy(() -> jdbc.update("""
                insert into consent_requests (student_id, token_hash, sent_to, sent_at, expires_at)
                values (?, 'h2', 'p@example.com', now(), now() - interval '1 day')""", studentId))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void consentRequestExpiresSevenDaysAfterSending() {
        jdbc.update("insert into consent_requests (student_id, token_hash, sent_to) values (?, 'h1', 'p@example.com')", studentId);
        Boolean sevenDays = jdbc.queryForObject(
                "select expires_at - sent_at = interval '7 days' from consent_requests where token_hash = 'h1'", Boolean.class);
        assertThat(sevenDays).isTrue();
    }
}
