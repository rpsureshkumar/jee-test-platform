package in.jeeplatform.backend.auth;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;

import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class AuthService {

    static final int MAX_FAILED_ATTEMPTS = 5;
    static final Duration LOCK_WINDOW = Duration.ofMinutes(15);
    private static final int BCRYPT_MAX_PASSWORD_BYTES = 72;

    private final AccountLookupRepository accounts;
    private final SignInFailureRepository failures;
    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();
    private final PasswordRepository passwords;
    private final Clock clock;
    // Checked when the email is unknown so that response time does not reveal which emails exist.
    private final String decoyHash = passwordEncoder.encode("decoy-password");

    AuthService(AccountLookupRepository accounts, SignInFailureRepository failures,
            PasswordRepository passwords, Clock clock) {
        this.accounts = accounts;
        this.failures = failures;
        this.passwords = passwords;
        this.clock = clock;
    }

    public SessionUser signIn(String rawEmail, String password) {
        String email = rawEmail.trim().toLowerCase(Locale.ROOT);
        Instant now = clock.instant();
        Instant windowStart = now.minus(LOCK_WINDOW);
        failures.deleteOlderThan(windowStart);
        if (failures.countSince(email, windowStart) >= MAX_FAILED_ATTEMPTS) {
            throw new SignInLockedException();
        }
        AccountRecord account = accounts.findByEmail(email).orElse(null);
        if (!passwordMatches(password, account) || !account.isActive()) {
            failures.record(email, now);
            throw new InvalidCredentialsException();
        }
        failures.clear(email);
        return new SessionUser(account.id(), account.role(), account.displayName(), account.email(),
                account.mustChangePassword());
    }

    public SessionUser changePassword(SessionUser user, String currentPassword, String newPassword) {
        String hash = passwords.findHash(user.id()).orElseThrow(NotSignedInException::new);
        if (!passwordEncoder.matches(currentPassword, hash)) {
            throw new PasswordChangeException("CURRENT_PASSWORD_WRONG", "Current password is wrong");
        }
        if (newPassword.equals(currentPassword)) {
            throw new PasswordChangeException("PASSWORD_UNCHANGED",
                    "Choose a password different from the current one");
        }
        passwords.update(user.id(), passwordEncoder.encode(newPassword));
        return new SessionUser(user.id(), user.role(), user.displayName(), user.email(), false);
    }

    private boolean passwordMatches(String password, AccountRecord account) {
        if (password.getBytes(StandardCharsets.UTF_8).length > BCRYPT_MAX_PASSWORD_BYTES) {
            return false;
        }
        String hash = account == null ? decoyHash : account.passwordHash();
        boolean matches = passwordEncoder.matches(password, hash);
        return account != null && matches;
    }
}
