package in.jeeplatform.backend.scoring;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import in.jeeplatform.backend.PostgresTestConfiguration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

@SpringBootTest(properties = {
        "ADMIN_EMAIL=admin@example.com", "ADMIN_PASSWORD=synthetic-test-password", "ADMIN_DISPLAY_NAME=Test Admin"})
@Import(PostgresTestConfiguration.class)
class RescoreServiceIT {

    private static final String QUESTION_ID = "rescore-test-q1";
    private static final String EMAIL_PATTERN = "rescore-student-%@example.com";

    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private ScoringService scoringService;
    @Autowired
    private RescoreService rescoreService;

    private final List<Long> attemptIds = new ArrayList<>();

    @BeforeEach
    void setUp() {
        clean();
        long adminId = jdbc.queryForObject("""
                insert into accounts (role, email, password_hash, display_name)
                values ('STUDENT', 'rescore-student-0@example.com', 'x', 'Creator') returning id
                """, Long.class);
        long testId = jdbc.queryForObject("""
                insert into tests (kind, exam_pattern, title, duration_minutes, created_by)
                values ('FULL_PAPER', 'MAIN', 'Rescore mock', 180, ?) returning id
                """, Long.class, adminId);
        long sectionId = jdbc.queryForObject("""
                insert into test_sections (test_id, subject, name, position, marking_scheme)
                values (?, 'Physics', 'Single correct', 1, '{"correct":4,"wrong":-1,"unattempted":0}'::jsonb)
                returning id
                """, Long.class, testId);
        long questionRow = jdbc.queryForObject("""
                insert into questions (question_id, version, exam, subject, chapter, topic, difficulty, type, stem,
                    options, answer, solution, imported_at)
                values (?, '1', 'JEE Main', 'Physics', 'units', 'si', 'easy', 'single', 'Stem',
                    '[{"key":"A","text":"a"},{"key":"B","text":"b"}]'::jsonb,
                    '{"accepted":[["A"]]}'::jsonb, 'Solution', now() - interval '1 day') returning id
                """, Long.class, QUESTION_ID);
        jdbc.update("insert into test_questions (test_section_id, position, question_row_id) values (?, 1, ?)",
                sectionId, questionRow);
        // Three students answered B, which is wrong under the first key.
        for (int index = 1; index <= 3; index++) {
            attemptIds.add(submittedAttempt(index, testId, questionRow));
        }
    }

    @AfterEach
    void clean() {
        jdbc.update("delete from attempts where student_id in (select id from accounts where email like ?)",
                EMAIL_PATTERN);
        jdbc.update("delete from tests where title = 'Rescore mock'");
        jdbc.update("delete from questions where question_id = ?", QUESTION_ID);
        jdbc.update("delete from accounts where email like ?", EMAIL_PATTERN);
    }

    private long submittedAttempt(int index, long testId, long questionRow) {
        long studentId = jdbc.queryForObject("""
                insert into accounts (role, email, password_hash, display_name)
                values ('STUDENT', ?, 'x', 'Student') returning id
                """, Long.class, "rescore-student-" + index + "@example.com");
        jdbc.update("""
                insert into students (account_id, target_exam, target_year, parent_name, parent_email)
                values (?, 'MAIN', 2027, 'Parent', ?)
                """, studentId, "rescore-parent-" + index + "@example.com");
        long attemptId = jdbc.queryForObject("""
                insert into attempts (student_id, test_id, started_at, ends_at, status, submitted_at)
                values (?, ?, now() - interval '2 hours', now() + interval '1 hour', 'SUBMITTED', now())
                returning id
                """, Long.class, studentId, testId);
        jdbc.update("""
                insert into attempt_answers (attempt_id, question_id, response, state)
                values (?, ?, '{"selected":["B"]}'::jsonb, 'ANSWERED')
                """, attemptId, questionRow);
        scoringService.scoreAttempt(attemptId);
        return attemptId;
    }

    private void importBonusVersion() {
        jdbc.update("""
                insert into questions (question_id, version, exam, subject, chapter, topic, difficulty, type, stem,
                    options, answer, solution)
                values (?, '2', 'JEE Main', 'Physics', 'units', 'si', 'easy', 'single', 'Stem',
                    '[{"key":"A","text":"a"},{"key":"B","text":"b"}]'::jsonb,
                    '{"accepted":[["A"]],"status":"bonus"}'::jsonb, 'Solution')
                """, QUESTION_ID);
    }

    private BigDecimal total(long attemptId) {
        return jdbc.queryForObject("select marks from attempt_subject_scores where attempt_id = ?",
                BigDecimal.class, attemptId);
    }

    @Test
    void whenTheQuestionBecomesABonusAllThreeAttemptsGetFullMarksAndNewTotals() {
        attemptIds.forEach(attemptId -> assertThat(total(attemptId)).isEqualByComparingTo("-1"));
        importBonusVersion();

        RescoreSummary summary = rescoreService.rescore(Map.of(QUESTION_ID, "Question made a bonus"));

        assertThat(summary.rescored()).isEqualTo(3);
        assertThat(summary.failed()).isZero();
        for (long attemptId : attemptIds) {
            assertThat(total(attemptId)).isEqualByComparingTo("4");
            assertThat(jdbc.queryForObject("select outcome from attempt_question_scores where attempt_id = ?",
                    String.class, attemptId)).isEqualTo("CORRECT");
        }
    }

    @Test
    void oldAndNewTotalAreKeptWithTheReason() {
        importBonusVersion();

        rescoreService.rescore(Map.of(QUESTION_ID, "Question made a bonus"));

        List<Map<String, Object>> history = jdbc.queryForList(
                "select reason, old_total, new_total from attempt_rescores where attempt_id = ?", attemptIds.get(0));
        assertThat(history).hasSize(1);
        assertThat(history.get(0).get("reason")).isEqualTo("Question made a bonus");
        assertThat((BigDecimal) history.get(0).get("old_total")).isEqualByComparingTo("-1");
        assertThat((BigDecimal) history.get(0).get("new_total")).isEqualByComparingTo("4");
    }

    @Test
    void attemptsStillInProgressAreLeftForTheirOwnSubmit() {
        jdbc.update("update attempts set status = 'IN_PROGRESS', submitted_at = null where id = ?",
                attemptIds.get(0));
        importBonusVersion();

        RescoreSummary summary = rescoreService.rescore(Map.of(QUESTION_ID, "Question made a bonus"));

        assertThat(summary.rescored()).isEqualTo(2);
        assertThat(total(attemptIds.get(0))).isEqualByComparingTo("-1");
    }
}
