package in.jeeplatform.backend.consent;

import jakarta.validation.Valid;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Public: the parent has no account, the unguessable link is the credential. */
@RestController
@RequestMapping("/api/consent")
public class ConsentController {

    private final ConsentService consentService;

    ConsentController(ConsentService consentService) {
        this.consentService = consentService;
    }

    @GetMapping("/{token}")
    public ConsentNoticeResponse notice(@PathVariable String token) {
        return consentService.getNotice(token);
    }

    @PostMapping("/{token}")
    public ConsentRecordedResponse agree(@PathVariable String token, @Valid @RequestBody ConsentRequest request) {
        return consentService.recordConsent(token, request);
    }
}
