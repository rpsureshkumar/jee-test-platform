package in.jeeplatform.backend.paper;

import java.util.Collections;
import java.util.List;
import java.util.Map;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import tools.jackson.databind.ObjectMapper;

@Repository
class ChapterTestRepository {

    private final JdbcTemplate jdbc;
    private final ObjectMapper objectMapper;

    ChapterTestRepository(JdbcTemplate jdbc, ObjectMapper objectMapper) {
        this.jdbc = jdbc;
        this.objectMapper = objectMapper;
    }

    /** Approved questions in the chapters, latest imported version of each. */
    List<QuestionCandidate> findApprovedQuestions(String subject, List<String> chapters) {
        String placeholders = String.join(", ", Collections.nCopies(chapters.size(), "?"));
        Object[] arguments = new Object[chapters.size() + 1];
        arguments[0] = subject;
        for (int index = 0; index < chapters.size(); index++) {
            arguments[index + 1] = chapters.get(index);
        }
        return jdbc.query("""
                select id, question_id, difficulty, type from current_questions
                where status = 'approved' and subject = ? and chapter in (%s)
                order by id
                """.formatted(placeholders),
                (rs, rowNumber) -> new QuestionCandidate(rs.getLong("id"), rs.getString("question_id"),
                        rs.getString("difficulty"), rs.getString("type")),
                arguments);
    }

    long insertTest(String title, ExamPattern pattern, int durationMinutes, long createdBy) {
        return jdbc.queryForObject("""
                insert into tests (kind, exam_pattern, title, duration_minutes, created_by)
                values ('CHAPTER', ?, ?, ?, ?) returning id
                """, Long.class, pattern.name(), title, durationMinutes, createdBy);
    }

    long insertSection(long testId, String subject, String name, int position, Map<String, Object> markingScheme) {
        return jdbc.queryForObject("""
                insert into test_sections (test_id, subject, name, position, marking_scheme)
                values (?, ?, ?, ?, ?::jsonb) returning id
                """, Long.class, testId, subject, name, position, objectMapper.writeValueAsString(markingScheme));
    }

    void insertQuestion(long sectionId, int position, long questionRowId) {
        jdbc.update("insert into test_questions (test_section_id, position, question_row_id) values (?, ?, ?)",
                sectionId, position, questionRowId);
    }
}
