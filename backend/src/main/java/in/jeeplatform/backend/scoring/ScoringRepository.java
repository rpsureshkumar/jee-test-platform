package in.jeeplatform.backend.scoring;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@Repository
class ScoringRepository {

    record QuestionToScore(long questionId, long sectionId, String subject, String type, JsonNode scheme,
            JsonNode answer, JsonNode response) {
    }

    record ScoredQuestion(long questionId, long sectionId, String subject, QuestionScore score) {
    }

    private final JdbcTemplate jdbc;
    private final ObjectMapper objectMapper;

    ScoringRepository(JdbcTemplate jdbc, ObjectMapper objectMapper) {
        this.jdbc = jdbc;
        this.objectMapper = objectMapper;
    }

    /** Every question of the attempt's test, with its response if one was saved. */
    List<QuestionToScore> findQuestionsToScore(long attemptId) {
        return jdbc.query("""
                select q.id, s.id as section_id, s.subject, cq.type, s.marking_scheme, cq.answer, aa.response
                from attempts a
                join test_sections s on s.test_id = a.test_id
                join test_questions tq on tq.test_section_id = s.id
                join questions q on q.id = tq.question_row_id
                join current_questions cq on cq.question_id = q.question_id
                left join attempt_answers aa on aa.attempt_id = a.id and aa.question_id = q.id
                where a.id = ?
                order by s.position, tq.position
                """, (rs, row) -> new QuestionToScore(rs.getLong("id"), rs.getLong("section_id"),
                rs.getString("subject"), rs.getString("type"), objectMapper.readTree(rs.getString("marking_scheme")),
                objectMapper.readTree(rs.getString("answer")), parse(rs.getString("response"))), attemptId);
    }

    /** Sum of the attempt's subject marks; zero when it has not been scored. */
    BigDecimal findTotal(long attemptId) {
        return jdbc.queryForObject("select coalesce(sum(marks), 0) from attempt_subject_scores where attempt_id = ?",
                BigDecimal.class, attemptId);
    }

    /** Submitted attempts whose test holds any version of one of these questions. */
    List<Long> findSubmittedAttemptIds(String questionId) {
        return jdbc.queryForList("""
                select distinct a.id
                from attempts a
                join test_sections s on s.test_id = a.test_id
                join test_questions tq on tq.test_section_id = s.id
                join questions q on q.id = tq.question_row_id
                where q.question_id = ? and a.status <> 'IN_PROGRESS'
                order by a.id
                """, Long.class, questionId);
    }

    void insertRescore(long attemptId, String questionId, String reason, BigDecimal oldTotal, BigDecimal newTotal) {
        jdbc.update("""
                insert into attempt_rescores (attempt_id, question_id, reason, old_total, new_total)
                values (?, ?, ?, ?, ?)
                """, attemptId, questionId, reason, oldTotal, newTotal);
    }

    /** Replaces any earlier scores of the attempt, so scoring twice leaves one set of rows. */
    void replaceScores(long attemptId, List<ScoredQuestion> questions, Map<Long, BigDecimal> sectionMarks,
            Map<Long, String> sectionSubjects, Map<String, BigDecimal> subjectMarks) {
        jdbc.update("delete from attempt_question_scores where attempt_id = ?", attemptId);
        jdbc.update("delete from attempt_section_scores where attempt_id = ?", attemptId);
        jdbc.update("delete from attempt_subject_scores where attempt_id = ?", attemptId);
        for (ScoredQuestion question : questions) {
            jdbc.update("""
                    insert into attempt_question_scores (attempt_id, question_id, section_id, subject, outcome, marks)
                    values (?, ?, ?, ?, ?, ?)
                    """, attemptId, question.questionId(), question.sectionId(), question.subject(),
                    question.score().outcome().name(), question.score().marks());
        }
        sectionMarks.forEach((sectionId, marks) -> jdbc.update("""
                insert into attempt_section_scores (attempt_id, section_id, subject, marks) values (?, ?, ?, ?)
                """, attemptId, sectionId, sectionSubjects.get(sectionId), marks));
        subjectMarks.forEach((subject, marks) -> jdbc.update("""
                insert into attempt_subject_scores (attempt_id, subject, marks) values (?, ?, ?)
                """, attemptId, subject, marks));
    }

    private JsonNode parse(String json) {
        return json == null ? null : objectMapper.readTree(json);
    }
}
