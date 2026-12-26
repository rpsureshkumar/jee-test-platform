package in.jeeplatform.backend.auth;

import java.sql.Timestamp;
import java.time.Instant;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
class SignInFailureRepository {

    private final JdbcTemplate jdbc;

    SignInFailureRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    int countSince(String email, Instant since) {
        Integer count = jdbc.queryForObject(
                "select count(*) from sign_in_failures where email = ? and failed_at > ?",
                Integer.class, email, Timestamp.from(since));
        return count == null ? 0 : count;
    }

    void record(String email, Instant failedAt) {
        jdbc.update("insert into sign_in_failures (email, failed_at) values (?, ?)", email, Timestamp.from(failedAt));
    }

    void clear(String email) {
        jdbc.update("delete from sign_in_failures where email = ?", email);
    }

    void deleteOlderThan(Instant cutoff) {
        jdbc.update("delete from sign_in_failures where failed_at < ?", Timestamp.from(cutoff));
    }
}
