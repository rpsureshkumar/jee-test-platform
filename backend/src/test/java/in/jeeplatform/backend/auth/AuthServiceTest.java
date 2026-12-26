package in.jeeplatform.backend.auth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

class AuthServiceTest {

    private static final Instant NOW = Instant.parse("2026-01-01T10:00:00Z");

    private AccountLookupRepository accounts;
    private SignInFailureRepository failures;
    private AuthService service;

    @BeforeEach
    void setUp() {
        accounts = mock(AccountLookupRepository.class);
        failures = mock(SignInFailureRepository.class);
        service = new AuthService(accounts, failures, mock(PasswordRepository.class), Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    void signInReturnsTheUserAndClearsEarlierFailures() {
        givenAccount("ACTIVE");

        SessionUser user = service.signIn("  Asha@Example.com ", "secret-password");

        assertEquals("Asha", user.displayName());
        assertEquals("STUDENT", user.role());
        verify(failures).clear("asha@example.com");
    }

    @Test
    void wrongPasswordRecordsAFailure() {
        givenAccount("ACTIVE");

        assertThrows(InvalidCredentialsException.class, () -> service.signIn("asha@example.com", "wrong"));

        verify(failures).record("asha@example.com", NOW);
    }

    @Test
    void unknownEmailRecordsAFailureToo() {
        when(accounts.findByEmail("x@example.com")).thenReturn(Optional.empty());

        assertThrows(InvalidCredentialsException.class, () -> service.signIn("x@example.com", "secret-password"));

        verify(failures).record("x@example.com", NOW);
    }

    @Test
    void disabledAccountCannotSignIn() {
        givenAccount("DISABLED");

        assertThrows(InvalidCredentialsException.class, () -> service.signIn("asha@example.com", "secret-password"));
    }

    @Test
    void fiveRecentFailuresLockSignInWithoutCheckingThePassword() {
        when(failures.countSince(eq("asha@example.com"), any())).thenReturn(5);

        assertThrows(SignInLockedException.class, () -> service.signIn("asha@example.com", "secret-password"));

        verify(accounts, never()).findByEmail(any());
    }

    @Test
    void failuresAreCountedOverTheLastFifteenMinutes() {
        givenAccount("ACTIVE");

        service.signIn("asha@example.com", "secret-password");

        verify(failures).countSince("asha@example.com", NOW.minusSeconds(15 * 60));
    }

    @Test
    void passwordLongerThanBcryptLimitIsRejected() {
        givenAccount("ACTIVE");

        assertThrows(InvalidCredentialsException.class, () -> service.signIn("asha@example.com", "a".repeat(100)));
    }

    private void givenAccount(String status) {
        String hash = new BCryptPasswordEncoder().encode("secret-password");
        when(accounts.findByEmail("asha@example.com"))
                .thenReturn(Optional.of(new AccountRecord(1, "STUDENT", "asha@example.com", hash, "Asha", status, false)));
    }
}
