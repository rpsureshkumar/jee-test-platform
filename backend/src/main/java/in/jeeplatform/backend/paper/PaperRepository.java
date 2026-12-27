package in.jeeplatform.backend.paper;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

@Repository
class PaperRepository {

    private final JdbcTemplate jdbc;
    private final ObjectMapper objectMapper;

    PaperRepository(JdbcTemplate jdbc, ObjectMapper objectMapper) {
        this.jdbc = jdbc;
        this.objectMapper = objectMapper;
    }

    /** Tests need an owner; the first admin account is the one that exists from the start. */
    Optional<Long> findFirstAdminId() {
        return jdbc.queryForList("select id from accounts where role = 'ADMIN' order by id limit 1", Long.class)
                .stream().findFirst();
    }

    boolean fullPaperExists(String title) {
        Integer count = jdbc.queryForObject("select count(*) from tests where kind = 'FULL_PAPER' and title = ?",
                Integer.class, title);
        return count != null && count > 0;
    }

    /**
     * Row ids of the current approved or published version of each question of one paper, by subject and then
     * by the number the question has in its subject.
     */
    Map<String, Map<Integer, Long>> findApprovedQuestionRows(PaperDefinition paper) {
        Map<String, Map<Integer, Long>> rows = new HashMap<>();
        jdbc.query("""
                select id, subject, number from current_questions
                where exam = ? and year = ? and paper = ? and question_id like ? and number is not null
                  and status in ('approved', 'published')
                order by number
                """, resultSet -> {
            rows.computeIfAbsent(resultSet.getString("subject"), subject -> new HashMap<>())
                    .put(resultSet.getInt("number"), resultSet.getLong("id"));
        }, paper.exam(), paper.year(), paper.paper(), paper.id() + "-%");
        return rows;
    }

    /** One test, its sections and their questions are stored together or not at all. */
    @Transactional
    void insertPaper(PaperDefinition paper, long adminId, List<PlannedSection> sections) {
        Long testId = jdbc.queryForObject("""
                insert into tests (kind, exam_pattern, title, duration_minutes, created_by)
                values ('FULL_PAPER', ?, ?, ?, ?) returning id
                """, Long.class, paper.examPattern(), paper.title(), PaperBuildService.DURATION_MINUTES, adminId);
        int position = 1;
        for (PlannedSection section : sections) {
            Long sectionId = jdbc.queryForObject("""
                    insert into test_sections (test_id, subject, name, position, marking_scheme)
                    values (?, ?, ?, ?, ?::jsonb) returning id
                    """, Long.class, testId, section.subject(), section.name(), position++,
                    objectMapper.writeValueAsString(section.scheme()));
            int questionPosition = 1;
            for (long questionRowId : section.questionRowIds()) {
                jdbc.update("insert into test_questions (test_section_id, position, question_row_id) values (?, ?, ?)",
                        sectionId, questionPosition++, questionRowId);
            }
        }
    }

    /** A section ready to store: its subject, name, scheme and the question rows in order. */
    record PlannedSection(String subject, String name, Map<String, Object> scheme, List<Long> questionRowIds) {
    }
}
