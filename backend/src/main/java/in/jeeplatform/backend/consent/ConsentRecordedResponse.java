package in.jeeplatform.backend.consent;

import java.time.Instant;

public record ConsentRecordedResponse(String noticeVersion, Instant consentedAt) {
}
