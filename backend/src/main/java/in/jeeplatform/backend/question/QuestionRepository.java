package in.jeeplatform.backend.question;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

@Repository
class QuestionRepository {

    // Both "bonus" and "bonus_if_attempted" keys start with this.
    private static final String BONUS_STATUS_PREFIX = "bonus";

    private final JdbcTemplate jdbc;
    private final ObjectMapper objectMapper;

    QuestionRepository(JdbcTemplate jdbc, ObjectMapper objectMapper) {
        this.jdbc = jdbc;
        this.objectMapper = objectMapper;
    }

    /** The version tests use now: the most recently imported one. */
    String findCurrentVersion(String questionId) {
        List<String> versions = jdbc.queryForList("""
                select version from current_questions where question_id = ?
                """, String.class, questionId);
        return versions.isEmpty() ? null : versions.get(0);
    }

    /**
     * Why attempts of this question must be re-scored if the file is stored now: empty for a new question or
     * an unchanged key. Called before save, while the current version is still the old one.
     */
    Optional<String> findKeyChangeReason(ParsedQuestion question) {
        List<Map<String, Object>> rows = jdbc.queryForList("""
                select answer = ?::jsonb as same_key, answer ->> 'status' as old_status
                from current_questions where question_id = ?
                """, toJson(question.answer()), question.questionId());
        if (rows.isEmpty() || Boolean.TRUE.equals(rows.get(0).get("same_key"))) {
            return Optional.empty();
        }
        Object newStatus = question.answer().get("status");
        boolean becomesBonus = newStatus != null && newStatus.toString().startsWith(BONUS_STATUS_PREFIX)
                && !newStatus.toString().equals(rows.get(0).get("old_status"));
        return Optional.of(becomesBonus ? "Question made a bonus" : "Answer key corrected");
    }

    /**
     * Stores a version. A version seen before (a file changed back to older content) is made current again
     * instead of inserted, because a question id and version pair is unique.
     */
    @Transactional
    void save(ParsedQuestion question, String version) {
        int revived = jdbc.update("""
                update questions set imported_at = now(), updated_at = now(), status = ?
                where question_id = ? and version = ?
                """, question.status(), question.questionId(), version);
        if (revived == 0) {
            insertVersion(question, version);
        }
    }

    private void insertVersion(ParsedQuestion question, String version) {
        Long id = jdbc.queryForObject("""
                insert into questions (question_id, version, exam, year, paper, number, subject, chapter, topic,
                    difficulty, type, stem, options, answer, solution, status)
                values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?::jsonb, ?::jsonb, ?, ?)
                returning id
                """, Long.class, question.questionId(), version, question.exam(), question.year(), question.paper(),
                question.number(), question.subject(), question.chapter(), question.topic(), question.difficulty(),
                question.type(), question.stem(), question.options() == null ? null : toJson(question.options()),
                toJson(question.answer()), question.solution(), question.status());
        for (ParsedQuestion.MediaReference media : question.media()) {
            jdbc.update("insert into question_media (question_id, path, alt_text) values (?, ?, ?)", id, media.file(),
                    media.altText());
        }
    }

    private String toJson(Object value) {
        return objectMapper.writeValueAsString(value);
    }
}
