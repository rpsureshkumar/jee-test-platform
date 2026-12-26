package in.jeeplatform.backend.question;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/** Read side of the question bank; the list shows only the latest imported version of each question. */
@Repository
class QuestionQueryRepository {

    private static final String MEDIA_URL_PREFIX = "/question-media/";

    private final JdbcTemplate jdbc;
    private final ObjectMapper objectMapper;

    QuestionQueryRepository(JdbcTemplate jdbc, ObjectMapper objectMapper) {
        this.jdbc = jdbc;
        this.objectMapper = objectMapper;
    }

    long count(QuestionFilter filter) {
        List<Object> arguments = new ArrayList<>();
        String where = whereClause(filter, arguments);
        return jdbc.queryForObject("select count(*) from current_questions" + where, Long.class, arguments.toArray());
    }

    List<QuestionSummaryResponse> findPage(QuestionFilter filter, int limit, int offset) {
        List<Object> arguments = new ArrayList<>();
        String where = whereClause(filter, arguments);
        arguments.add(limit);
        arguments.add(offset);
        return jdbc.query("select id, question_id, exam, year, subject, chapter, topic, difficulty, type, status, "
                        + "stem from current_questions" + where
                        + " order by subject, chapter, year desc nulls last, number nulls last, id limit ? offset ?",
                (row, index) -> new QuestionSummaryResponse(row.getLong("id"), row.getString("question_id"),
                        row.getString("exam"), (Integer) row.getObject("year"), row.getString("subject"),
                        row.getString("chapter"), row.getString("topic"), row.getString("difficulty"),
                        row.getString("type"), row.getString("status"), row.getString("stem")),
                arguments.toArray());
    }

    List<ChapterCountResponse> countByChapter(QuestionFilter filter) {
        List<Object> arguments = new ArrayList<>();
        String where = whereClause(filter, arguments);
        return jdbc.query("select subject, chapter, count(*) as total from current_questions" + where
                        + " group by subject, chapter order by subject, chapter",
                (row, index) -> new ChapterCountResponse(row.getString("subject"), row.getString("chapter"),
                        row.getLong("total")),
                arguments.toArray());
    }

    Optional<QuestionDetailResponse> findDetail(long id) {
        List<QuestionDetailResponse> found = jdbc.query("""
                select id, question_id, exam, year, paper, number, subject, chapter, topic, difficulty, type, status,
                    stem, options::text as options, answer::text as answer, solution
                from questions where id = ?
                """, (row, index) -> new QuestionDetailResponse(row.getLong("id"), row.getString("question_id"),
                row.getString("exam"), (Integer) row.getObject("year"), (Integer) row.getObject("paper"),
                (Integer) row.getObject("number"), row.getString("subject"), row.getString("chapter"),
                row.getString("topic"), row.getString("difficulty"), row.getString("type"), row.getString("status"),
                row.getString("stem"), parse(row.getString("options")), parse(row.getString("answer")),
                row.getString("solution"), findMedia(id)), id);
        return found.stream().findFirst();
    }

    private List<QuestionMediaResponse> findMedia(long questionRowId) {
        return jdbc.query("select path, alt_text from question_media where question_id = ? order by id",
                (row, index) -> new QuestionMediaResponse(MEDIA_URL_PREFIX + row.getString("path"),
                        row.getString("alt_text")),
                questionRowId);
    }

    private JsonNode parse(String json) {
        return json == null ? null : objectMapper.readTree(json);
    }

    private static String whereClause(QuestionFilter filter, List<Object> arguments) {
        List<String> conditions = new ArrayList<>();
        addEquals(conditions, arguments, "subject", filter.subject());
        addEquals(conditions, arguments, "chapter", filter.chapter());
        addEquals(conditions, arguments, "type", filter.type());
        addEquals(conditions, arguments, "difficulty", filter.difficulty());
        addEquals(conditions, arguments, "exam", filter.exam());
        addEquals(conditions, arguments, "year", filter.year());
        return conditions.isEmpty() ? "" : " where " + String.join(" and ", conditions);
    }

    // Column names are fixed strings from the calls above; only values are bound.
    private static void addEquals(List<String> conditions, List<Object> arguments, String column, Object value) {
        if (value != null) {
            conditions.add(column + " = ?");
            arguments.add(value);
        }
    }
}
