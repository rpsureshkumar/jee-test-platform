package in.jeeplatform.backend.consent;

import java.time.Instant;

public record ConsentNoticeResponse(String studentName, String noticeVersion, String noticeText, Instant expiresAt) {
}
