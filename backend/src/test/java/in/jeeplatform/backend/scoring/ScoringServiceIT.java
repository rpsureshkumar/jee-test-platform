package in.jeeplatform.backend.scoring;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import in.jeeplatform.backend.PostgresTestConfiguration;
import in.jeeplatform.backend.attempt.AttemptService;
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
class ScoringServiceIT {

    private static final String STUDENT_EMAIL = "scoring-student@example.com";
    private static final String MULTIPLE_SCHEME = """
            {"correct":4,"wrong":-2,"unattempted":0,"partial":[
              {"correct_options":[2,3,4],"chosen_correct":1,"marks":1}]}
            """;

    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private ScoringService scoringService;
    @Autowired
    private AttemptService attemptService;

    private long studentId;
    private long attemptId;
    private long partialQuestion;
    private long wrongQuestion;
    private long blankQuestion;

    @BeforeEach
    void setUp() {
        clean();
        studentId = jdbc.queryForObject("""
                insert into accounts (role, email, password_hash, display_name)
                values ('STUDENT', ?, 'x', 'Student') returning id
                """, Long.class, STUDENT_EMAIL);
        jdbc.update("""
                insert into students (account_id, target_exam, target_year, parent_name, parent_email)
                values (?, 'ADVANCED', 2027, 'Parent', 'scoring-parent@example.com')
                """, studentId);
        long testId = jdbc.queryForObject("""
                insert into tests (kind, exam_pattern, title, duration_minutes, created_by)
                values ('FULL_PAPER', 'ADVANCED', 'Scoring mock', 180, ?) returning id
                """, Long.class, studentId);
        long sectionId = jdbc.queryForObject("""
                insert into test_sections (test_id, subject, name, position, marking_scheme)
                values (?, 'Physics', 'One or more correct', 1, ?::jsonb) returning id
                """, Long.class, testId, MULTIPLE_SCHEME);
        partialQuestion = insertQuestion("scoring-test-q1", sectionId, 1);
        wrongQuestion = insertQuestion("scoring-test-q2", sectionId, 2);
        blankQuestion = insertQuestion("scoring-test-q3", sectionId, 3);
        attemptId = jdbc.queryForObject("""
                insert into attempts (student_id, test_id, ends_at) values (?, ?, now() + interval '3 hours')
                returning id
                """, Long.class, studentId, testId);
        saveAnswer(partialQuestion, "{\"selected\":[\"A\"]}");
        saveAnswer(wrongQuestion, "{\"selected\":[\"A\",\"B\"]}");
    }

    @AfterEach
    void clean() {
        jdbc.update("delete from attempts where student_id in (select id from accounts where email = ?)",
                STUDENT_EMAIL);
        jdbc.update("delete from tests where title = 'Scoring mock'");
        jdbc.update("delete from questions where question_id like 'scoring-test-%'");
        jdbc.update("delete from accounts where email = ?", STUDENT_EMAIL);
    }

    private long insertQuestion(String name, long sectionId, int position) {
        long id = jdbc.queryForObject("""
                insert into questions (question_id, version, exam, subject, chapter, topic, difficulty, type, stem,
                    options, answer, solution)
                values (?, '1', 'JEE Advanced', 'Physics', 'units', 'si', 'easy', 'multiple', 'Stem',
                    '[{"key":"A","text":"a"},{"key":"B","text":"b"},{"key":"C","text":"c"}]'::jsonb,
                    '{"accepted":[["A","C"]]}'::jsonb, 'Solution') returning id
                """, Long.class, name);
        jdbc.update("insert into test_questions (test_section_id, position, question_row_id) values (?, ?, ?)",
                sectionId, position, id);
        return id;
    }

    private void saveAnswer(long questionId, String response) {
        jdbc.update("""
                insert into attempt_answers (attempt_id, question_id, response, state)
                values (?, ?, ?::jsonb, 'ANSWERED')
                """, attemptId, questionId, response);
    }

    @Test
    void scoringStoresMarksPerQuestionSectionAndSubject() {
        scoringService.scoreAttempt(attemptId);

        Map<Long, BigDecimal> perQuestion = new java.util.HashMap<>();
        jdbc.query("select question_id, marks from attempt_question_scores where attempt_id = ?",
                rs -> {
                    perQuestion.put(rs.getLong("question_id"), rs.getBigDecimal("marks"));
                }, attemptId);
        assertThat(perQuestion.get(partialQuestion)).isEqualByComparingTo("1");
        assertThat(perQuestion.get(wrongQuestion)).isEqualByComparingTo("-2");
        assertThat(perQuestion.get(blankQuestion)).isEqualByComparingTo("0");
        assertThat(jdbc.queryForObject("select marks from attempt_section_scores where attempt_id = ?",
                BigDecimal.class, attemptId)).isEqualByComparingTo("-1");
        assertThat(jdbc.queryForObject(
                "select marks from attempt_subject_scores where attempt_id = ? and subject = 'Physics'",
                BigDecimal.class, attemptId)).isEqualByComparingTo("-1");
    }

    @Test
    void scoringAgainReplacesTheEarlierScoresInsteadOfAddingToThem() {
        scoringService.scoreAttempt(attemptId);
        scoringService.scoreAttempt(attemptId);

        assertThat(jdbc.queryForObject("select count(*) from attempt_question_scores where attempt_id = ?",
                Integer.class, attemptId)).isEqualTo(3);
        assertThat(jdbc.queryForObject("select count(*) from attempt_subject_scores where attempt_id = ?",
                Integer.class, attemptId)).isEqualTo(1);
    }

    @Test
    void submittingAnAttemptScoresItAndASecondSubmitLeavesTheScoreAlone() {
        attemptService.submit(studentId, attemptId);
        attemptService.submit(studentId, attemptId);

        List<String> outcomes = jdbc.queryForList(
                "select outcome from attempt_question_scores where attempt_id = ? order by question_id",
                String.class, attemptId);
        assertThat(outcomes).containsExactly("PARTIAL", "WRONG", "UNATTEMPTED");
    }
}
