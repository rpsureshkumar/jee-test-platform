package in.jeeplatform.backend.consent;

import in.jeeplatform.backend.auth.NotSignedInException;
import in.jeeplatform.backend.auth.SessionUserAccess;

import jakarta.servlet.http.HttpServletRequest;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Admin-only; the role check is done for the whole /api/admin prefix by AdminAccessFilter. */
@RestController
@RequestMapping("/api/admin/students/{id}")
public class AdminConsentController {

    private final ConsentService consentService;

    AdminConsentController(ConsentService consentService) {
        this.consentService = consentService;
    }

    @PostMapping("/consent-link")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void resendLink(@PathVariable long id, HttpServletRequest request) {
        consentService.resendLink(id, adminId(request));
    }

    @PostMapping("/consent/withdraw")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void withdraw(@PathVariable long id, HttpServletRequest request) {
        consentService.withdraw(id, adminId(request));
    }

    private static long adminId(HttpServletRequest request) {
        return SessionUserAccess.find(request).orElseThrow(NotSignedInException::new).id();
    }
}
