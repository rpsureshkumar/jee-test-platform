package in.jeeplatform.backend.paper;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

@Repository
class TestListRepository {

    private static final TypeReference<Map<String, Object>> SCHEME_TYPE = new TypeReference<>() { };

    private final JdbcTemplate jdbc;
    private final ObjectMapper objectMapper;

    TestListRepository(JdbcTemplate jdbc, ObjectMapper objectMapper) {
        this.jdbc = jdbc;
        this.objectMapper = objectMapper;
    }

    List<TestSummaryResponse> findByKind(TestKind kind) {
        Map<Long, List<TestSectionResponse>> sectionsByTest = new LinkedHashMap<>();
        Map<Long, Integer> questionTotals = new LinkedHashMap<>();
        jdbc.query("""
                select s.test_id, s.name, s.subject, s.position, s.marking_scheme::text as marking_scheme,
                       (select count(*) from test_questions q where q.test_section_id = s.id) as question_count
                from test_sections s join tests t on t.id = s.test_id
                where t.kind = ?
                order by s.test_id, s.position
                """, resultSet -> {
            long testId = resultSet.getLong("test_id");
            int questionCount = resultSet.getInt("question_count");
            Map<String, Object> scheme = objectMapper.readValue(resultSet.getString("marking_scheme"), SCHEME_TYPE);
            double correctMarks = scheme.get("correct") instanceof Number number ? number.doubleValue() : 0;
            sectionsByTest.computeIfAbsent(testId, id -> new ArrayList<>()).add(new TestSectionResponse(
                    resultSet.getString("name"), resultSet.getString("subject"), resultSet.getInt("position"),
                    questionCount, correctMarks * questionCount, scheme));
            questionTotals.merge(testId, questionCount, Integer::sum);
        }, kind.name());
        return jdbc.query("""
                select id, exam_pattern, title, duration_minutes from tests where kind = ? order by title, id
                """, (resultSet, rowNumber) -> {
            long id = resultSet.getLong("id");
            List<TestSectionResponse> sections = sectionsByTest.getOrDefault(id, List.of());
            double totalMarks = sections.stream().mapToDouble(TestSectionResponse::maxMarks).sum();
            return new TestSummaryResponse(id, kind, resultSet.getString("exam_pattern"), resultSet.getString("title"),
                    resultSet.getInt("duration_minutes"), questionTotals.getOrDefault(id, 0), totalMarks, sections);
        }, kind.name());
    }
}
