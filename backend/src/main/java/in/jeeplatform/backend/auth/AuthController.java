package in.jeeplatform.backend.auth;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/sign-in")
    public SessionUser signIn(@Valid @RequestBody SignInRequest request, HttpServletRequest httpRequest) {
        SessionUser user = authService.signIn(request.email(), request.password());
        if (httpRequest.getSession(false) != null) {
            // A new session id after sign-in prevents session fixation.
            httpRequest.changeSessionId();
        }
        httpRequest.getSession(true).setAttribute(SessionUserAccess.ATTRIBUTE, user);
        return user;
    }

    @PostMapping("/sign-out")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void signOut(HttpServletRequest httpRequest) {
        HttpSession session = httpRequest.getSession(false);
        if (session != null) {
            session.invalidate();
        }
    }

    @PostMapping("/change-password")
    public SessionUser changePassword(@Valid @RequestBody ChangePasswordRequest request,
            HttpServletRequest httpRequest) {
        SessionUser current = SessionUserAccess.find(httpRequest).orElseThrow(NotSignedInException::new);
        SessionUser updated = authService.changePassword(current, request.currentPassword(), request.newPassword());
        httpRequest.getSession(false).setAttribute(SessionUserAccess.ATTRIBUTE, updated);
        return updated;
    }

    @GetMapping("/me")
    public SessionUser me(HttpServletRequest httpRequest) {
        return SessionUserAccess.find(httpRequest).orElseThrow(NotSignedInException::new);
    }
}
