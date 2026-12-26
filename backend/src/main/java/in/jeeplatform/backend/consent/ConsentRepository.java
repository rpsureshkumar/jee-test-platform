package in.jeeplatform.backend.consent;

import java.time.Instant;
import java.util.Optional;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
class ConsentRepository {

    record LinkRow(long studentId, String studentName, Instant expiresAt, Instant usedAt, boolean expired) {
    }

    record Notice(String version, String text) {
    }

    private final JdbcTemplate jdbc;

    ConsentRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    Optional<ParentContact> findParentContact(long studentId) {
        return jdbc.query("""
                select a.id, a.display_name, s.parent_name, s.parent_email
                from accounts a join students s on s.account_id = a.id
                where a.role = 'STUDENT' and a.id = ?
                """, (rs, row) -> new ParentContact(rs.getLong("id"), rs.getString("display_name"),
                rs.getString("parent_name"), rs.getString("parent_email")), studentId).stream().findFirst();
    }

    /** Serialises consent changes for one student so two requests cannot both record consent. */
    void lockStudent(long studentId) {
        jdbc.query("select 1 from students where account_id = ? for update", rs -> {
        }, studentId);
    }

    boolean hasActiveConsent(long studentId) {
        Integer count = jdbc.queryForObject(
                "select count(*) from consents where student_id = ? and withdrawn_at is null", Integer.class,
                studentId);
        return count != null && count > 0;
    }

    long insertRequest(long studentId, String tokenHash, String sentTo) {
        Long id = jdbc.queryForObject(
                "insert into consent_requests (student_id, token_hash, sent_to) values (?, ?, ?) returning id",
                Long.class, studentId, tokenHash, sentTo);
        return id == null ? 0 : id;
    }

    void invalidateOtherRequests(long studentId, long keepRequestId) {
        jdbc.update("update consent_requests set used_at = now(), updated_at = now() "
                + "where student_id = ? and id <> ? and used_at is null", studentId, keepRequestId);
    }

    Optional<LinkRow> findLink(String tokenHash) {
        return jdbc.query("""
                select r.student_id, a.display_name, r.expires_at, r.used_at, r.expires_at <= now() as expired
                from consent_requests r join accounts a on a.id = r.student_id
                where r.token_hash = ?
                """, (rs, row) -> new LinkRow(rs.getLong("student_id"), rs.getString("display_name"),
                rs.getTimestamp("expires_at").toInstant(),
                rs.getTimestamp("used_at") == null ? null : rs.getTimestamp("used_at").toInstant(),
                rs.getBoolean("expired")), tokenHash).stream().findFirst();
    }

    /** Marks the link used only if it is still unused and unexpired; false means someone else got there first. */
    boolean markUsed(String tokenHash) {
        return jdbc.update("update consent_requests set used_at = now(), updated_at = now() "
                + "where token_hash = ? and used_at is null and expires_at > now()", tokenHash) == 1;
    }

    Notice latestNotice() {
        return jdbc.queryForObject(
                "select version, text from consent_notices order by published_at desc, id desc limit 1",
                (rs, row) -> new Notice(rs.getString("version"), rs.getString("text")));
    }

    Instant insertConsent(long studentId, String parentName, String noticeVersion) {
        return jdbc.queryForObject("""
                insert into consents (student_id, parent_name, notice_version, method)
                values (?, ?, ?, 'EMAIL_LINK') returning consented_at
                """, (rs, row) -> rs.getTimestamp("consented_at").toInstant(), studentId, parentName, noticeVersion);
    }

    boolean withdraw(long studentId) {
        return jdbc.update("update consents set withdrawn_at = now(), updated_at = now() "
                + "where student_id = ? and withdrawn_at is null", studentId) > 0;
    }
}
