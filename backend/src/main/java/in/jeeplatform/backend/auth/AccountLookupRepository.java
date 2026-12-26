package in.jeeplatform.backend.auth;

import java.util.Optional;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
class AccountLookupRepository {

    private final JdbcTemplate jdbc;

    AccountLookupRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    Optional<AccountRecord> findByEmail(String email) {
        return jdbc.query(
                "select id, role, email, password_hash, display_name, status, must_change_password "
                        + "from accounts where lower(email) = lower(?)",
                (rs, rowNumber) -> new AccountRecord(rs.getLong("id"), rs.getString("role"), rs.getString("email"),
                        rs.getString("password_hash"), rs.getString("display_name"), rs.getString("status"),
                        rs.getBoolean("must_change_password")),
                email).stream().findFirst();
    }
}
