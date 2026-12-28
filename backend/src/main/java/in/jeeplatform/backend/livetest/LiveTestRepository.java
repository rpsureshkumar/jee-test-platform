package in.jeeplatform.backend.livetest;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

@Repository
class LiveTestRepository {

    // Invited = active account with a consent on record that has not been withdrawn.
    private static final String SELECT = """
            select l.id, l.test_id, t.kind, t.duration_minutes, l.title, l.starts_at, l.ends_at,
                   (select count(*) from students s
                      join accounts a on a.id = s.account_id
                     where a.status = 'ACTIVE'
                       and exists (select 1 from consents c
                                    where c.student_id = s.account_id and c.withdrawn_at is null)) as invited
              from live_tests l join tests t on t.id = l.test_id
            """;

    private static final RowMapper<LiveTestRecord> MAPPER = (rs, rowNumber) -> new LiveTestRecord(rs.getLong("id"),
            rs.getLong("test_id"), rs.getString("kind"), rs.getInt("duration_minutes"), rs.getString("title"),
            rs.getTimestamp("starts_at").toInstant(), rs.getTimestamp("ends_at").toInstant(), rs.getInt("invited"));

    private final JdbcTemplate jdbc;

    LiveTestRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** Duration of the test in minutes, empty when there is no such test. */
    Optional<Integer> findTestDuration(long testId) {
        return jdbc.query("select duration_minutes from tests where id = ?", (rs, rowNumber) -> rs.getInt(1), testId)
                .stream().findFirst();
    }

    long insert(long testId, String title, Instant startsAt, Instant endsAt, long createdBy) {
        return jdbc.queryForObject("""
                insert into live_tests (test_id, title, starts_at, ends_at, created_by)
                values (?, ?, ?, ?, ?) returning id
                """, Long.class, testId, title, Timestamp.from(startsAt), Timestamp.from(endsAt), createdBy);
    }

    void update(long id, long testId, String title, Instant startsAt, Instant endsAt) {
        jdbc.update("""
                update live_tests set test_id = ?, title = ?, starts_at = ?, ends_at = ?, updated_at = now()
                 where id = ?
                """, testId, title, Timestamp.from(startsAt), Timestamp.from(endsAt), id);
    }

    void delete(long id) {
        jdbc.update("delete from live_tests where id = ?", id);
    }

    Optional<LiveTestRecord> findById(long id) {
        return jdbc.query(SELECT + " where l.id = ?", MAPPER, id).stream().findFirst();
    }

    /** Live tests whose window closes after the given moment, soonest first. */
    List<LiveTestRecord> findEndingAfter(Instant moment) {
        return jdbc.query(SELECT + " where l.ends_at > ? order by l.starts_at, l.id", MAPPER,
                Timestamp.from(moment));
    }

    /** The student's attempt id for each live test they joined, keyed by live test id. */
    Map<Long, Long> findAttemptIdsByLiveTest(long studentId) {
        Map<Long, Long> attemptIds = new HashMap<>();
        jdbc.query("select live_test_id, id from attempts where student_id = ? and live_test_id is not null",
                rs -> {
                    attemptIds.put(rs.getLong("live_test_id"), rs.getLong("id"));
                }, studentId);
        return attemptIds;
    }

    List<LiveTestRecord> findAll() {
        return jdbc.query(SELECT + " order by l.starts_at desc, l.id desc", MAPPER);
    }
}
