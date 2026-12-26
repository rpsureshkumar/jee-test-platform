package in.jeeplatform.backend.auth;

import java.util.Optional;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
class PasswordRepository {

    private final JdbcTemplate jdbc;

    PasswordRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    Optional<String> findHash(long accountId) {
        return jdbc.queryForList("select password_hash from accounts where id = ?", String.class, accountId)
                .stream().findFirst();
    }

    void update(long accountId, String hash) {
        jdbc.update("update accounts set password_hash = ?, must_change_password = false where id = ?", hash,
                accountId);
    }
}
