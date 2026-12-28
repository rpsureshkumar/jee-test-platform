package in.jeeplatform.backend.question;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import in.jeeplatform.backend.PostgresTestConfiguration;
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
class QuestionsSchemaTest {

    @Autowired
    private JdbcTemplate jdbc;

    @BeforeEach
    void clean() {
        jdbc.update("delete from questions");
    }

    private int insert(String id, String version, String chapter, String importedAt) {
        return jdbc.update("""
                insert into questions (question_id, version, exam, year, paper, number, subject, chapter, topic,
                    difficulty, type, stem, options, answer, solution, status, imported_at)
                values (?, ?, 'JEE Advanced', 2024, 2, 1, 'Chemistry', ?, 'bohr-model', 'easy', 'single', 'Stem',
                    '[{"key":"A","text":"x"}]'::jsonb, '{"accepted":[["A"]]}'::jsonb, 'Solution', 'approved',
                    ?::timestamptz)
                """, id, version, chapter, importedAt);
    }

    @Test
    void twoVersionsAreKeptAndTheLatestIsCurrent() {
        insert("adv-2024-p2-che-01", "hash1", "atomic-structure", "2026-01-01T00:00:00Z");
        insert("adv-2024-p2-che-01", "hash2", "atomic-structure", "2026-02-01T00:00:00Z");

        assertThat(jdbc.queryForObject("select count(*) from questions", Integer.class)).isEqualTo(2);
        assertThat(jdbc.queryForList("select version from current_questions", String.class)).containsExactly("hash2");
    }

    @Test
    void sameVersionTwiceIsRefused() {
        insert("adv-2024-p2-che-01", "hash1", "atomic-structure", "2026-01-01T00:00:00Z");
        assertThatThrownBy(() -> insert("adv-2024-p2-che-01", "hash1", "atomic-structure", "2026-02-01T00:00:00Z"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void missingChapterIsRefused() {
        assertThatThrownBy(() -> insert("q1", "h", null, "2026-01-01T00:00:00Z"))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> insert("q1", "h", "  ", "2026-01-01T00:00:00Z"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void mediaBelongsToOneVersion() {
        insert("q1", "h1", "atomic-structure", "2026-01-01T00:00:00Z");
        Long id = jdbc.queryForObject("select id from questions where question_id = 'q1'", Long.class);
        jdbc.update("insert into question_media (question_id, path, alt_text) values (?, 'media/q1/a.svg', 'Circuit')", id);
        assertThat(jdbc.queryForObject("select count(*) from question_media where question_id = ?", Integer.class, id))
                .isEqualTo(1);
    }

    @Test
    void aLongFigureDescriptionIsKept() {
        insert("q1", "h1", "atomic-structure", "2026-01-01T00:00:00Z");
        Long id = jdbc.queryForObject("select id from questions where question_id = 'q1'", Long.class);
        String description = "A benzene ring with a bromine atom. ".repeat(40);
        jdbc.update("insert into question_media (question_id, path, alt_text) values (?, 'media/q1/a.svg', ?)", id,
                description);
        assertThat(jdbc.queryForObject("select alt_text from question_media where question_id = ?", String.class, id))
                .isEqualTo(description);
    }
}
