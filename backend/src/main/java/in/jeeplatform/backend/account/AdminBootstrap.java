package in.jeeplatform.backend.account;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Component;

/** Creates the first admin account from environment variables when no admin exists yet. */
@Component
public class AdminBootstrap implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminBootstrap.class);

    private final JdbcTemplate jdbc;
    private final String email;
    private final String password;
    private final String displayName;

    AdminBootstrap(JdbcTemplate jdbc,
                   @Value("${ADMIN_EMAIL:}") String email,
                   @Value("${ADMIN_PASSWORD:}") String password,
                   @Value("${ADMIN_DISPLAY_NAME:Administrator}") String displayName) {
        this.jdbc = jdbc;
        this.email = email.trim();
        this.password = password;
        this.displayName = displayName.isBlank() ? "Administrator" : displayName.trim();
    }

    @Override
    public void run(ApplicationArguments args) {
        if (email.isEmpty() || password.isEmpty()) {
            log.info("ADMIN_EMAIL or ADMIN_PASSWORD not set; skipping admin creation");
            return;
        }
        Integer admins = jdbc.queryForObject("select count(*) from accounts where role = 'ADMIN'", Integer.class);
        if (admins != null && admins > 0) {
            return;
        }
        String hash = new BCryptPasswordEncoder().encode(password);
        jdbc.update("insert into accounts (role, email, password_hash, display_name) values ('ADMIN', ?, ?, ?)",
                email, hash, displayName);
        log.info("Created the first admin account");
    }
}
