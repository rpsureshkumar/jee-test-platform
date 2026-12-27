package in.jeeplatform.backend.attempt;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@Repository
class AttemptRepository {

    record AttemptRow(long id, long studentId, long testId, String testTitle, String status, Instant startedAt,
            Instant endsAt) {
    }

    record TestRow(long id, int durationMinutes) {
    }

    private static final String ATTEMPT_SELECT = """
            select a.id, a.student_id, a.test_id, t.title, a.status, a.started_at, a.ends_at
            from attempts a join tests t on t.id = a.test_id
            """;

    private final JdbcTemplate jdbc;
    private final ObjectMapper objectMapper;

    AttemptRepository(JdbcTemplate jdbc, ObjectMapper objectMapper) {
        this.jdbc = jdbc;
        this.objectMapper = objectMapper;
    }

    Optional<TestRow> findTest(long testId) {
        return jdbc.query("select id, duration_minutes from tests where id = ?",
                (rs, row) -> new TestRow(rs.getLong("id"), rs.getInt("duration_minutes")), testId).stream()
                .findFirst();
    }

    /** Serialises starts for one student so two devices cannot both create an attempt. */
    void lockStudent(long studentId) {
        jdbc.query("select 1 from students where account_id = ? for update", rs -> {
        }, studentId);
    }

    Optional<AttemptRow> findInProgress(long studentId, long testId) {
        return jdbc.query(ATTEMPT_SELECT + " where a.student_id = ? and a.test_id = ? and a.status = 'IN_PROGRESS'",
                this::mapAttempt, studentId, testId).stream().findFirst();
    }

    Optional<AttemptRow> findOwned(long attemptId, long studentId) {
        return jdbc.query(ATTEMPT_SELECT + " where a.id = ? and a.student_id = ?", this::mapAttempt, attemptId,
                studentId).stream().findFirst();
    }

    long insert(long studentId, long testId, Instant startedAt, Instant endsAt) {
        return jdbc.queryForObject("""
                insert into attempts (student_id, test_id, started_at, ends_at) values (?, ?, ?, ?) returning id
                """, Long.class, studentId, testId, Timestamp.from(startedAt), Timestamp.from(endsAt));
    }

    // The answer key and solution columns are deliberately not selected.
    List<AttemptQuestionResponse> findQuestions(long testId) {
        return jdbc.query("""
                select q.id, q.question_id, s.name as section, tq.position, q.subject, q.type, q.stem, q.options
                from test_sections s
                join test_questions tq on tq.test_section_id = s.id
                join questions q on q.id = tq.question_row_id
                where s.test_id = ?
                order by s.position, tq.position
                """, (rs, row) -> new AttemptQuestionResponse(rs.getLong("id"), rs.getString("question_id"),
                rs.getString("section"), rs.getInt("position"), rs.getString("subject"), rs.getString("type"),
                rs.getString("stem"), parse(rs.getString("options"))), testId);
    }

    List<SavedResponse> findResponses(long attemptId) {
        return jdbc.query("""
                select question_id, response, state, time_spent_seconds, saved_at
                from attempt_answers where attempt_id = ? order by question_id
                """, (rs, row) -> new SavedResponse(rs.getLong("question_id"), parse(rs.getString("response")),
                rs.getString("state"), rs.getInt("time_spent_seconds"), rs.getTimestamp("saved_at").toInstant()),
                attemptId);
    }

    private AttemptRow mapAttempt(ResultSet rs, int row) throws SQLException {
        return new AttemptRow(rs.getLong("id"), rs.getLong("student_id"), rs.getLong("test_id"),
                rs.getString("title"), rs.getString("status"), rs.getTimestamp("started_at").toInstant(),
                rs.getTimestamp("ends_at").toInstant());
    }

    private JsonNode parse(String json) {
        return json == null ? null : objectMapper.readTree(json);
    }
}
