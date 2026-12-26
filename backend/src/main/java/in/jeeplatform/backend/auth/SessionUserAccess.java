package in.jeeplatform.backend.auth;

import java.util.Optional;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

public final class SessionUserAccess {

    static final String ATTRIBUTE = "signedInUser";

    private SessionUserAccess() {
    }

    public static Optional<SessionUser> find(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session != null && session.getAttribute(ATTRIBUTE) instanceof SessionUser user) {
            return Optional.of(user);
        }
        return Optional.empty();
    }
}
