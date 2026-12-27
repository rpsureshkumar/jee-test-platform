package in.jeeplatform.backend.attempt;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import in.jeeplatform.backend.PostgresTestConfiguration;
import org.junit.jupiter.api.AfterEach;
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
class AttemptsSchemaTest {

    private static final String INSERT_ATTEMPT = """
            insert into attempts (student_id, test_id, ends_at, status, submitted_at)
            values (?, ?, now() + interval '3 hours', ?, case when ? = 'IN_PROGRESS' then null else now() end)
            returning id
            """;

    @Autowired
    private JdbcTemplate jdbc;

    private long studentId;
    private long testId;
    private long questionId;

    @BeforeEach
    void setUp() {
        clean();
        studentId = jdbc.queryForObject("""
                insert into accounts (role, email, password_hash, display_name)
                values ('STUDENT', 'attempt-student@example.com', 'x', 'Student') returning id
                """, Long.class);
        jdbc.update("""
                insert into students (account_id, target_exam, target_year, parent_name, parent_email)
                values (?, 'MAIN', 2027, 'Parent', 'attempt-parent@example.com')
                """, studentId);
        testId = jdbc.queryForObject("""
                insert into tests (kind, exam_pattern, title, duration_minutes, created_by)
                values ('FULL_PAPER', 'MAIN', 'Attempt mock', 180, ?) returning id
                """, Long.class, studentId);
        questionId = jdbc.queryForObject("""
                insert into questions (question_id, version, exam, subject, chapter, topic, difficulty, type, stem,
                    options, answer, solution)
                values ('attempt-test-q1', '1', 'JEE Main', 'Physics', 'units', 'si', 'easy', 'single', 'Stem',
                    '[{"key":"A","text":"x"}]'::jsonb, '{"accepted":[["A"]]}'::jsonb, 'Solution') returning id
                """, Long.class);
    }

    @AfterEach
    void clean() {
        jdbc.update("delete from attempts where student_id in "
                + "(select id from accounts where email = 'attempt-student@example.com')");
        jdbc.update("delete from tests where title = 'Attempt mock'");
        jdbc.update("delete from questions where question_id like 'attempt-test-%'");
        jdbc.update("delete from accounts where email = 'attempt-student@example.com'");
    }

    private long insertAttempt(String status) {
        return jdbc.queryForObject(INSERT_ATTEMPT, Long.class, studentId, testId, status, status);
    }

    @Test
    void secondInProgressAttemptForSameStudentAndTestIsRejected() {
        insertAttempt("IN_PROGRESS");

        assertThatThrownBy(() -> insertAttempt("IN_PROGRESS")).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void newAttemptIsAllowedOnceThePreviousOneIsSubmitted() {
        insertAttempt("SUBMITTED");
        insertAttempt("AUTO_SUBMITTED");

        insertAttempt("IN_PROGRESS");
    }

    @Test
    void savingAnAnswerTwiceKeepsOnlyTheLatestResponse() {
        long attemptId = insertAttempt("IN_PROGRESS");
        String upsert = """
                insert into attempt_answers (attempt_id, question_id, response, state, time_spent_seconds)
                values (?, ?, ?::jsonb, 'ANSWERED', ?)
                on conflict (attempt_id, question_id) do update
                set response = excluded.response, state = excluded.state,
                    time_spent_seconds = excluded.time_spent_seconds, saved_at = now(), updated_at = now()
                """;
        jdbc.update(upsert, attemptId, questionId, "{\"selected\":[\"A\"]}", 10);
        jdbc.update(upsert, attemptId, questionId, "{\"selected\":[\"B\"]}", 25);

        assertThat(jdbc.queryForObject("select count(*) from attempt_answers where attempt_id = ?", Integer.class,
                attemptId)).isEqualTo(1);
        assertThat(jdbc.queryForObject("select response ->> 'selected' from attempt_answers where attempt_id = ?",
                String.class, attemptId)).isEqualTo("[\"B\"]");
    }

    @Test
    void duplicateAnswerRowAndUnknownStateAreRejected() {
        long attemptId = insertAttempt("IN_PROGRESS");
        jdbc.update("insert into attempt_answers (attempt_id, question_id) values (?, ?)", attemptId, questionId);

        assertThatThrownBy(() -> jdbc.update(
                "insert into attempt_answers (attempt_id, question_id) values (?, ?)", attemptId, questionId))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbc.update(
                "update attempt_answers set state = 'DONE' where attempt_id = ?", attemptId))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void submittedTimeMustMatchStatus() {
        assertThatThrownBy(() -> jdbc.update("""
                insert into attempts (student_id, test_id, ends_at, status)
                values (?, ?, now() + interval '1 hour', 'SUBMITTED')
                """, studentId, testId)).isInstanceOf(DataIntegrityViolationException.class);
    }
}
