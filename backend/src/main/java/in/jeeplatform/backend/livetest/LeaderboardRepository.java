package in.jeeplatform.backend.livetest;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
class LeaderboardRepository {

    private final JdbcTemplate jdbc;

    LeaderboardRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** Every student with a submitted attempt at the live test, with subject marks and wrong-answer count. */
    List<LeaderboardEntryRecord> findSubmittedEntries(long liveTestId) {
        Map<Long, Map<String, BigDecimal>> subjectMarksByAttempt = new LinkedHashMap<>();
        jdbc.query("""
                select a.id, s.subject, s.marks
                  from attempts a join attempt_subject_scores s on s.attempt_id = a.id
                 where a.live_test_id = ? and a.status in ('SUBMITTED', 'AUTO_SUBMITTED')
                 order by a.id, s.subject
                """, rs -> {
                    subjectMarksByAttempt.computeIfAbsent(rs.getLong("id"), key -> new LinkedHashMap<>())
                            .put(rs.getString("subject"), rs.getBigDecimal("marks"));
                }, liveTestId);

        List<LeaderboardEntryRecord> entries = new ArrayList<>();
        jdbc.query("""
                select a.id, a.student_id, acc.display_name, st.hidden_from_leaderboard,
                       (select count(*) from attempt_question_scores q
                         where q.attempt_id = a.id and q.outcome = 'WRONG') as wrong_answers
                  from attempts a
                  join students st on st.account_id = a.student_id
                  join accounts acc on acc.id = a.student_id
                 where a.live_test_id = ? and a.status in ('SUBMITTED', 'AUTO_SUBMITTED')
                """, rs -> {
                    Map<String, BigDecimal> subjectMarks = subjectMarksByAttempt.getOrDefault(rs.getLong("id"),
                            Map.of());
                    BigDecimal total = subjectMarks.values().stream().reduce(BigDecimal.ZERO, BigDecimal::add);
                    entries.add(new LeaderboardEntryRecord(rs.getLong("student_id"), rs.getString("display_name"),
                            rs.getBoolean("hidden_from_leaderboard"), total, rs.getInt("wrong_answers"),
                            subjectMarks));
                }, liveTestId);
        return entries;
    }
}
