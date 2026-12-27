package in.jeeplatform.backend.paper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import in.jeeplatform.backend.PostgresTestConfiguration;
import java.util.List;
import java.util.Map;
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
class TestsSchemaTest {

    private static final String SCHEME = "{\"correct\":4,\"wrong\":-1,\"unattempted\":0}";

    @Autowired
    private JdbcTemplate jdbc;

    private long accountId;

    @BeforeEach
    void setUp() {
        clean();
        accountId = jdbc.queryForObject("""
                insert into accounts (role, email, password_hash, display_name)
                values ('ADMIN', 'paper-author@example.com', 'x', 'Author') returning id
                """, Long.class);
    }

    @AfterEach
    void clean() {
        jdbc.update("delete from tests");
        jdbc.update("delete from questions where question_id like 'paper-test-%'");
        jdbc.update("delete from accounts where email = 'paper-author@example.com'");
    }

    private long insertTest() {
        return jdbc.queryForObject("""
                insert into tests (kind, exam_pattern, title, duration_minutes, created_by)
                values ('FULL_PAPER', 'MAIN', 'Mock 1', 180, ?) returning id
                """, Long.class, accountId);
    }

    private long insertSection(long testId, String subject, int position, String scheme) {
        return jdbc.queryForObject("""
                insert into test_sections (test_id, subject, name, position, marking_scheme)
                values (?, ?, 'Section', ?, ?::jsonb) returning id
                """, Long.class, testId, subject, position, scheme);
    }

    private long insertQuestion(String questionId, String version) {
        return jdbc.queryForObject("""
                insert into questions (question_id, version, exam, subject, chapter, topic, difficulty, type, stem,
                    options, answer, solution)
                values (?, ?, 'JEE Main', 'Physics', 'units', 'si', 'easy', 'single', 'Stem',
                    '[{"key":"A","text":"x"}]'::jsonb, '{"accepted":[["A"]]}'::jsonb, 'Solution') returning id
                """, Long.class, questionId, version);
    }

    @Test
    void threeSectionsKeepQuestionOrderAndVersion() {
        long testId = insertTest();
        String[] subjects = {"Physics", "Chemistry", "Mathematics"};
        long[] sections = new long[3];
        for (int i = 0; i < 3; i++) {
            sections[i] = insertSection(testId, subjects[i], i + 1, SCHEME);
        }
        long oldVersion = insertQuestion("paper-test-q1", "v1");
        long newVersion = insertQuestion("paper-test-q1", "v2");
        long other = insertQuestion("paper-test-q2", "v1");
        // inserted out of order on purpose
        jdbc.update("insert into test_questions (test_section_id, position, question_row_id) values (?, 2, ?)",
                sections[0], other);
        jdbc.update("insert into test_questions (test_section_id, position, question_row_id) values (?, 1, ?)",
                sections[0], oldVersion);

        List<Map<String, Object>> rows = jdbc.queryForList("""
                select tq.position, q.question_id, q.version
                from test_questions tq join questions q on q.id = tq.question_row_id
                where tq.test_section_id = ? order by tq.position
                """, sections[0]);
        assertThat(rows).extracting(r -> r.get("version")).containsExactly("v1", "v1");
        assertThat(rows).extracting(r -> r.get("question_id")).containsExactly("paper-test-q1", "paper-test-q2");
        // the newer version exists but the stored test still points at the old one
        assertThat(newVersion).isNotEqualTo(oldVersion);
        assertThat(jdbc.queryForObject("select count(*) from test_sections where test_id = ?", Integer.class, testId))
                .isEqualTo(3);
    }

    @Test
    void sectionWithoutMarkingSchemeIsRefused() {
        long testId = insertTest();
        assertThatThrownBy(() -> jdbc.update(
                "insert into test_sections (test_id, subject, name, position) values (?, 'Physics', 'Section', 1)", testId))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> insertSection(testId, "Physics", 1, "{\"correct\":4}"))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> insertSection(testId, "Physics", 1, "null"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void duplicatePositionsAreRefused() {
        long testId = insertTest();
        long section = insertSection(testId, "Physics", 1, SCHEME);
        assertThatThrownBy(() -> insertSection(testId, "Chemistry", 1, SCHEME))
                .isInstanceOf(DataIntegrityViolationException.class);
        long q1 = insertQuestion("paper-test-q1", "v1");
        long q2 = insertQuestion("paper-test-q2", "v1");
        jdbc.update("insert into test_questions (test_section_id, position, question_row_id) values (?, 1, ?)", section, q1);
        assertThatThrownBy(() -> jdbc.update(
                "insert into test_questions (test_section_id, position, question_row_id) values (?, 1, ?)", section, q2))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void invalidKindIsRefused() {
        assertThatThrownBy(() -> jdbc.update("""
                insert into tests (kind, exam_pattern, title, duration_minutes, created_by)
                values ('QUIZ', 'MAIN', 'T', 60, ?)
                """, accountId)).isInstanceOf(DataIntegrityViolationException.class);
    }
}
