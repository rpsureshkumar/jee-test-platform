package in.jeeplatform.backend.student;

import java.util.List;
import java.util.Optional;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

@Repository
class StudentRepository {

    private static final String SELECT_STUDENTS = """
            select a.id, a.display_name, a.email, a.status, a.must_change_password,
                   s.target_exam, s.target_year, s.parent_name, s.parent_email, s.parent_phone, p.code as plan,
                   exists (select 1 from consents c where c.student_id = a.id and c.withdrawn_at is null) as consented,
                   lc.consented_at, lc.withdrawn_at
            from accounts a
            join students s on s.account_id = a.id
            left join account_plans ap on ap.account_id = a.id and ap.ends_at is null
            left join plans p on p.id = ap.plan_id
            left join lateral (select c.consented_at, c.withdrawn_at from consents c where c.student_id = a.id
                               order by c.consented_at desc, c.id desc limit 1) lc on true
            where a.role = 'STUDENT'
            """;

    private static final RowMapper<StudentResponse> STUDENT_MAPPER = (rs, rowNumber) -> new StudentResponse(
            rs.getLong("id"), rs.getString("display_name"), rs.getString("email"),
            TargetExam.valueOf(rs.getString("target_exam")), rs.getInt("target_year"), rs.getString("parent_name"),
            rs.getString("parent_email"), rs.getString("parent_phone"), rs.getString("status"), rs.getString("plan"),
            rs.getBoolean("must_change_password"), rs.getBoolean("consented"), consentStatus(rs),
            rs.getTimestamp("consented_at") == null ? null : rs.getTimestamp("consented_at").toInstant());

    private static String consentStatus(java.sql.ResultSet rs) throws java.sql.SQLException {
        if (rs.getTimestamp("consented_at") == null) {
            return "WAITING";
        }
        return rs.getTimestamp("withdrawn_at") == null ? "GIVEN" : "WITHDRAWN";
    }

    private final JdbcTemplate jdbc;

    StudentRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    List<StudentResponse> findAll() {
        return jdbc.query(SELECT_STUDENTS + " order by a.id", STUDENT_MAPPER);
    }

    Optional<StudentResponse> findById(long id) {
        return jdbc.query(SELECT_STUDENTS + " and a.id = ?", STUDENT_MAPPER, id).stream().findFirst();
    }

    int countActive() {
        Integer count = jdbc.queryForObject(
                "select count(*) from accounts where role = 'STUDENT' and status = 'ACTIVE'", Integer.class);
        return count == null ? 0 : count;
    }

    boolean emailInUse(String email, long exceptAccountId) {
        Integer count = jdbc.queryForObject(
                "select count(*) from accounts where lower(email) = lower(?) and id <> ?", Integer.class, email,
                exceptAccountId);
        return count != null && count > 0;
    }

    /** Serialises changes to the active-student count so two requests cannot both pass the limit check. */
    void lockStudentCount() {
        jdbc.query("select pg_advisory_xact_lock(10001)", rs -> {
        });
    }

    long insertAccount(StudentRequest request, String email, String passwordHash) {
        Long id = jdbc.queryForObject("""
                insert into accounts (role, email, password_hash, display_name, status, must_change_password)
                values ('STUDENT', ?, ?, ?, 'ACTIVE', true) returning id
                """, Long.class, email, passwordHash, request.displayName().trim());
        return id == null ? 0 : id;
    }

    void insertStudent(long accountId, StudentRequest request) {
        jdbc.update("""
                insert into students (account_id, target_exam, target_year, parent_name, parent_email, parent_phone)
                values (?, ?, ?, ?, ?, ?)
                """, accountId, request.targetExam().name(), request.targetYear(), request.parentName().trim(),
                request.parentEmail().trim(), blankToNull(request.parentPhone()));
    }

    void assignFreePlan(long accountId) {
        jdbc.update("insert into account_plans (account_id, plan_id) select ?, id from plans where code = 'free'",
                accountId);
    }

    void updateAccount(long id, String email, String displayName) {
        jdbc.update("update accounts set email = ?, display_name = ?, updated_at = now() where id = ?", email,
                displayName.trim(), id);
    }

    void updateStudent(long id, StudentRequest request) {
        jdbc.update("""
                update students set target_exam = ?, target_year = ?, parent_name = ?, parent_email = ?,
                       parent_phone = ?, updated_at = now()
                where account_id = ?
                """, request.targetExam().name(), request.targetYear(), request.parentName().trim(),
                request.parentEmail().trim(), blankToNull(request.parentPhone()), id);
    }

    void updatePassword(long id, String passwordHash) {
        jdbc.update("update accounts set password_hash = ?, must_change_password = true, updated_at = now() "
                + "where id = ?", passwordHash, id);
    }

    void disable(long id) {
        jdbc.update("update accounts set status = 'DISABLED', updated_at = now() where id = ?", id);
    }

    void removeNameFromConsents(long studentId) {
        jdbc.update("update consents set parent_name = null, updated_at = now() where student_id = ?", studentId);
    }

    void deleteSignInFailures(String email) {
        jdbc.update("delete from sign_in_failures where lower(email) = lower(?)", email);
    }

    /** Student, parent contact, consent links and plan rows go with the account through their foreign keys. */
    void deleteAccount(long id) {
        jdbc.update("delete from accounts where id = ?", id);
    }

    void insertAuditEntry(long actorId, String action, String targetType, long targetId) {
        jdbc.update("insert into audit_log (actor_id, action, target_type, target_id) values (?, ?, ?, ?)", actorId,
                action, targetType, targetId);
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
