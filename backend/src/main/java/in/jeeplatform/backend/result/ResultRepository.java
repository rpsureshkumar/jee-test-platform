package in.jeeplatform.backend.result;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@Repository
class ResultRepository {

    /** liveTestEndsAt is null for a practice test. */
    record AttemptHeader(long id, String testTitle, String status, Instant submittedAt, Instant liveTestEndsAt,
            Long liveTestId) {
    }

    private final JdbcTemplate jdbc;
    private final ObjectMapper objectMapper;

    ResultRepository(JdbcTemplate jdbc, ObjectMapper objectMapper) {
        this.jdbc = jdbc;
        this.objectMapper = objectMapper;
    }

    Optional<AttemptHeader> findOwnedHeader(long attemptId, long studentId) {
        return jdbc.query("""
                select a.id, t.title, a.status, a.submitted_at, lt.ends_at as live_ends_at, a.live_test_id
                from attempts a
                join tests t on t.id = a.test_id
                left join live_tests lt on lt.id = a.live_test_id
                where a.id = ? and a.student_id = ?
                """, (rs, row) -> new AttemptHeader(rs.getLong("id"), rs.getString("title"),
                rs.getString("status"), toInstant(rs.getTimestamp("submitted_at")),
                toInstant(rs.getTimestamp("live_ends_at")), (Long) rs.getObject("live_test_id")), attemptId, studentId).stream().findFirst();
    }

    /**
     * Every question of the test in paper order, with the stored score and the student's saved response. The type
     * and answer come from the current version of the question, the same key the attempt was scored against.
     */
    List<ResultResponse.QuestionResult> findQuestionResults(long attemptId) {
        return jdbc.query("""
                select q.id, q.question_id, s.id as section_id, s.name as section, tq.position, s.subject, cq.type,
                    q.stem, q.options, cq.answer, q.solution, sc.outcome, sc.marks, aa.response,
                    coalesce(aa.time_spent_seconds, 0) as time_spent_seconds
                from attempts a
                join test_sections s on s.test_id = a.test_id
                join test_questions tq on tq.test_section_id = s.id
                join questions q on q.id = tq.question_row_id
                join current_questions cq on cq.question_id = q.question_id
                join attempt_question_scores sc on sc.attempt_id = a.id and sc.question_id = q.id
                left join attempt_answers aa on aa.attempt_id = a.id and aa.question_id = q.id
                where a.id = ?
                order by s.position, tq.position
                """, (rs, row) -> new ResultResponse.QuestionResult(rs.getLong("id"), rs.getString("question_id"),
                rs.getLong("section_id"), rs.getString("section"), rs.getInt("position"), rs.getString("subject"),
                rs.getString("type"), rs.getString("stem"), parse(rs.getString("options")),
                parse(rs.getString("response")), parse(rs.getString("answer")), rs.getString("outcome"),
                rs.getBigDecimal("marks"), rs.getInt("time_spent_seconds"), rs.getString("solution")), attemptId);
    }

    BigDecimal sumMarks(long attemptId) {
        return jdbc.queryForObject("select coalesce(sum(marks), 0) from attempt_subject_scores where attempt_id = ?",
                BigDecimal.class, attemptId);
    }

    private static Instant toInstant(Timestamp timestamp) {
        return timestamp == null ? null : timestamp.toInstant();
    }

    private JsonNode parse(String json) {
        return json == null ? null : objectMapper.readTree(json);
    }
}
