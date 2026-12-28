package in.jeeplatform.backend.attempt;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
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

    record QuestionShape(String type, JsonNode options) {
    }

    record TestRow(long id, int durationMinutes) {
    }

    record LiveTestRow(long id, long testId, Instant startsAt, Instant endsAt) {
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

    Optional<LiveTestRow> findLiveTest(long liveTestId) {
        return jdbc.query("select id, test_id, starts_at, ends_at from live_tests where id = ?",
                (rs, row) -> new LiveTestRow(rs.getLong("id"), rs.getLong("test_id"),
                        rs.getTimestamp("starts_at").toInstant(), rs.getTimestamp("ends_at").toInstant()),
                liveTestId).stream().findFirst();
    }

    /** The student's attempt at a live test in any state; a live test can be written only once. */
    Optional<AttemptRow> findByLiveTest(long studentId, long liveTestId) {
        return jdbc.query(ATTEMPT_SELECT + " where a.student_id = ? and a.live_test_id = ?", this::mapAttempt,
                studentId, liveTestId).stream().findFirst();
    }

    long insertLive(long studentId, long testId, long liveTestId, Instant startedAt, Instant endsAt) {
        return jdbc.queryForObject("""
                insert into attempts (student_id, test_id, live_test_id, started_at, ends_at)
                values (?, ?, ?, ?, ?) returning id
                """, Long.class, studentId, testId, liveTestId, Timestamp.from(startedAt), Timestamp.from(endsAt));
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

    /** The type and options of a question, only if it is part of the given test. */
    Optional<QuestionShape> findQuestionInTest(long testId, long questionId) {
        return jdbc.query("""
                select q.type, q.options
                from test_questions tq
                join test_sections s on s.id = tq.test_section_id
                join questions q on q.id = tq.question_row_id
                where s.test_id = ? and q.id = ?
                """, (rs, row) -> new QuestionShape(rs.getString("type"), parse(rs.getString("options"))), testId,
                questionId).stream().findFirst();
    }

    /** Locks the attempt row so a save and a later submit cannot interleave. */
    Optional<AttemptRow> findOwnedForUpdate(long attemptId, long studentId) {
        return jdbc.query(ATTEMPT_SELECT + " where a.id = ? and a.student_id = ? for update of a", this::mapAttempt,
                attemptId, studentId).stream().findFirst();
    }

    SavedResponse saveResponse(long attemptId, long questionId, JsonNode response, String state,
            int timeSpentSeconds, Instant savedAt) {
        jdbc.update("""
                insert into attempt_answers (attempt_id, question_id, response, state, time_spent_seconds, saved_at)
                values (?, ?, ?::jsonb, ?, ?, ?)
                on conflict (attempt_id, question_id) do update set response = excluded.response,
                    state = excluded.state, time_spent_seconds = excluded.time_spent_seconds,
                    saved_at = excluded.saved_at, updated_at = now()
                """, attemptId, questionId, response == null || response.isNull() ? null : response.toString(), state,
                timeSpentSeconds, Timestamp.from(savedAt));
        return new SavedResponse(questionId, response == null || response.isNull() ? null : response, state,
                timeSpentSeconds, savedAt);
    }

    Optional<AttemptRow> findForUpdate(long attemptId) {
        return jdbc.query(ATTEMPT_SELECT + " where a.id = ? for update of a", this::mapAttempt, attemptId).stream()
                .findFirst();
    }

    List<Long> findInProgressEndedBefore(Instant moment) {
        return jdbc.queryForList("select id from attempts where status = 'IN_PROGRESS' and ends_at <= ? order by id",
                Long.class, Timestamp.from(moment));
    }

    /** Only moves an attempt that is still running, so a second call changes nothing. */
    boolean markSubmitted(long attemptId, String status, Instant submittedAt) {
        return jdbc.update("""
                update attempts set status = ?, submitted_at = ?, updated_at = now()
                where id = ? and status = 'IN_PROGRESS'
                """, status, Timestamp.from(submittedAt), attemptId) == 1;
    }

    Instant findSubmittedAt(long attemptId) {
        return jdbc.queryForObject("select submitted_at from attempts where id = ?", Timestamp.class, attemptId)
                .toInstant();
    }

    int countQuestions(long testId) {
        return jdbc.queryForObject("""
                select count(*) from test_questions tq join test_sections s on s.id = tq.test_section_id
                where s.test_id = ?
                """, Integer.class, testId);
    }

    /** Saved answers grouped by state; questions never saved are not in the result. */
    Map<String, Integer> countSavedByState(long attemptId) {
        Map<String, Integer> counts = new HashMap<>();
        jdbc.query("select state, count(*) as total from attempt_answers where attempt_id = ? group by state",
                rs -> {
                    counts.put(rs.getString("state"), rs.getInt("total"));
                }, attemptId);
        return counts;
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
