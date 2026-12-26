package in.jeeplatform.backend.consent;

import jakarta.servlet.http.HttpServletRequest;

import in.jeeplatform.backend.auth.NotSignedInException;
import in.jeeplatform.backend.auth.SessionUserAccess;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Lets a signed-in student see whether their parent's consent is in place. */
@RestController
@RequestMapping("/api/me/consent")
public class StudentConsentController {

    private final ConsentService consentService;

    StudentConsentController(ConsentService consentService) {
        this.consentService = consentService;
    }

    @GetMapping
    public StudentConsentResponse status(HttpServletRequest request) {
        long studentId = SessionUserAccess.find(request).orElseThrow(NotSignedInException::new).id();
        return new StudentConsentResponse(consentService.hasActiveConsent(studentId));
    }
}
