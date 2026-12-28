package in.jeeplatform.backend.consent;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;

import in.jeeplatform.backend.audit.AuditAction;
import in.jeeplatform.backend.audit.AuditLogService;
import in.jeeplatform.backend.student.StudentNotFoundException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@Service
public class ConsentService {

    private static final Logger LOGGER = LoggerFactory.getLogger(ConsentService.class);
    private static final int TOKEN_BYTES = 32;
    private static final String NOT_VALID_MESSAGE = "This link is not valid.";
    private static final String EXPIRED_MESSAGE = "This link has expired. Ask for a new one.";
    private static final String USED_MESSAGE = "This link has already been used. Ask for a new one.";

    private final ConsentRepository consents;
    private final ConsentLinkSender sender;
    private final AuditLogService auditLog;
    private final String linkBaseUrl;
    private final boolean required;
    private final SecureRandom random = new SecureRandom();

    ConsentService(ConsentRepository consents, ConsentLinkSender sender, AuditLogService auditLog, String linkBaseUrl) {
        this(consents, sender, auditLog, linkBaseUrl, true);
    }

    /** @param required false only for local trials: students may start tests before a parent has consented */
    @Autowired
    ConsentService(ConsentRepository consents, ConsentLinkSender sender, AuditLogService auditLog,
            @Value("${app.consent.link-base-url:http://localhost:5173/consent}") String linkBaseUrl,
            @Value("${app.consent.required:true}") boolean required) {
        this.consents = consents;
        this.sender = sender;
        this.auditLog = auditLog;
        this.linkBaseUrl = linkBaseUrl.endsWith("/") ? linkBaseUrl : linkBaseUrl + "/";
        this.required = required;
        if (!required) {
            LOGGER.warn("Parent consent is switched off (CONSENT_REQUIRED=false): students can start tests without it");
        }
    }

    /**
     * Called while a student is being added. The email goes out only after the student is saved, and a failed
     * email must not undo the student: the admin can resend from the student list.
     */
    @Transactional
    public void sendLinkForNewStudent(long studentId) {
        ParentContact parent = requireParent(studentId);
        String link = issueLink(parent);
        runAfterCommit(() -> {
            try {
                sender.send(parent, link);
            } catch (RuntimeException failure) {
                LOGGER.warn("Consent link for student {} was not sent: {}", studentId, failure.getMessage());
            }
        });
    }

    public void resendLink(long studentId, long adminId) {
        ParentContact parent = requireParent(studentId);
        if (consents.hasActiveConsent(studentId)) {
            throw new ConsentException(HttpStatus.CONFLICT, "CONFLICT", "Consent has already been given");
        }
        sender.send(parent, issueLink(parent));
        auditLog.recordStudentAction(adminId, AuditAction.CONSENT_LINK_RESENT, studentId);
    }

    /** True when the student may take tests: a parent consented, or consent is switched off. */
    public boolean hasActiveConsent(long studentId) {
        return !required || consents.hasActiveConsent(studentId);
    }

    public ConsentNoticeResponse getNotice(String token) {
        ConsentRepository.LinkRow link = requireUsableLink(hash(token));
        ConsentRepository.Notice notice = consents.latestNotice();
        return new ConsentNoticeResponse(link.studentName(), notice.version(), notice.text(), link.expiresAt());
    }

    @Transactional
    public ConsentRecordedResponse recordConsent(String token, ConsentRequest request) {
        String tokenHash = hash(token);
        ConsentRepository.LinkRow link = consents.findLink(tokenHash)
                .orElseThrow(() -> new ConsentException(HttpStatus.NOT_FOUND, "NOT_FOUND", NOT_VALID_MESSAGE));
        consents.lockStudent(link.studentId());
        // The conditional update is the single-use gate: only one of two simultaneous posts can win it.
        if (!consents.markUsed(tokenHash)) {
            throw unusable(requireLink(tokenHash));
        }
        if (consents.hasActiveConsent(link.studentId())) {
            throw new ConsentException(HttpStatus.CONFLICT, "CONFLICT", "Consent has already been given");
        }
        ConsentRepository.Notice notice = consents.latestNotice();
        Instant consentedAt = consents.insertConsent(link.studentId(), request.parentName().trim(),
                notice.version());
        return new ConsentRecordedResponse(notice.version(), consentedAt);
    }

    @Transactional
    public void withdraw(long studentId, long adminId) {
        requireParent(studentId);
        consents.lockStudent(studentId);
        if (!consents.withdraw(studentId)) {
            throw new ConsentException(HttpStatus.CONFLICT, "CONFLICT", "There is no consent to withdraw");
        }
        auditLog.recordStudentAction(adminId, AuditAction.CONSENT_WITHDRAWN, studentId);
    }

    // Only the hash is stored, so a copy of the database cannot be used to open anyone's link.
    private String issueLink(ParentContact parent) {
        byte[] bytes = new byte[TOKEN_BYTES];
        random.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        long requestId = consents.insertRequest(parent.studentId(), hash(token), parent.parentEmail());
        consents.invalidateOtherRequests(parent.studentId(), requestId);
        return linkBaseUrl + token;
    }

    private ConsentRepository.LinkRow requireUsableLink(String tokenHash) {
        ConsentRepository.LinkRow link = requireLink(tokenHash);
        if (link.usedAt() != null || link.expired()) {
            throw unusable(link);
        }
        return link;
    }

    private ConsentRepository.LinkRow requireLink(String tokenHash) {
        return consents.findLink(tokenHash)
                .orElseThrow(() -> new ConsentException(HttpStatus.NOT_FOUND, "NOT_FOUND", NOT_VALID_MESSAGE));
    }

    private static ConsentException unusable(ConsentRepository.LinkRow link) {
        String message = link.usedAt() != null ? USED_MESSAGE : EXPIRED_MESSAGE;
        return new ConsentException(HttpStatus.GONE, "GONE", message);
    }

    private ParentContact requireParent(long studentId) {
        return consents.findParentContact(studentId).orElseThrow(StudentNotFoundException::new);
    }

    private static void runAfterCommit(Runnable action) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            action.run();
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                action.run();
            }
        });
    }

    private static String hash(String token) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException missing) {
            throw new IllegalStateException("SHA-256 is always available", missing);
        }
    }
}
