package in.jeeplatform.backend.consent;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.Optional;

import in.jeeplatform.backend.audit.AuditAction;
import in.jeeplatform.backend.audit.AuditLogService;
import in.jeeplatform.backend.student.StudentNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpStatus;

class ConsentServiceTest {

    private static final ParentContact PARENT = new ParentContact(7, "Asha", "Meena", "meena@example.com");
    private static final Instant NOW = Instant.parse("2026-12-26T10:00:00Z");

    private ConsentRepository repository;
    private ConsentLinkSender sender;
    private AuditLogService auditLog;
    private ConsentService service;

    @BeforeEach
    void setUp() {
        repository = mock(ConsentRepository.class);
        sender = mock(ConsentLinkSender.class);
        auditLog = mock(AuditLogService.class);
        service = new ConsentService(repository, sender, auditLog, "https://app.example/consent");
        when(repository.findParentContact(7)).thenReturn(Optional.of(PARENT));
        when(repository.insertRequest(anyLong(), anyString(), anyString())).thenReturn(1L);
        when(repository.latestNotice()).thenReturn(new ConsentRepository.Notice("1.0", "Notice"));
    }

    @Test
    void newStudentLinkIsSentToTheParentAndOnlyItsHashIsStored() {
        service.sendLinkForNewStudent(7);

        ArgumentCaptor<String> link = ArgumentCaptor.forClass(String.class);
        verify(sender).send(any(), link.capture());
        ArgumentCaptor<String> hash = ArgumentCaptor.forClass(String.class);
        verify(repository).insertRequest(anyLong(), hash.capture(), anyString());
        String token = link.getValue().substring("https://app.example/consent/".length());
        assertEquals(43, token.length());
        assertEquals(64, hash.getValue().length());
        assertFalse(hash.getValue().contains(token));
    }

    @Test
    void aFailingSenderDoesNotFailAddingAStudent() {
        org.mockito.Mockito.doThrow(new ConsentException(HttpStatus.BAD_GATEWAY, "EMAIL_FAILED", "down"))
                .when(sender).send(any(), anyString());

        service.sendLinkForNewStudent(7);

        verify(repository).insertRequest(anyLong(), anyString(), anyString());
    }

    @Test
    void resendRetiresEarlierLinks() {
        service.resendLink(7, 1);

        verify(repository).invalidateOtherRequests(7, 1);
        verify(sender).send(any(), anyString());
        verify(auditLog).recordStudentAction(1, AuditAction.CONSENT_LINK_RESENT, 7);
    }

    @Test
    void resendIsRefusedWhenConsentIsAlreadyGiven() {
        when(repository.hasActiveConsent(7)).thenReturn(true);

        ConsentException error = assertThrows(ConsentException.class, () -> service.resendLink(7, 1));

        assertEquals(HttpStatus.CONFLICT, error.status());
        verify(sender, never()).send(any(), anyString());
        verify(auditLog, never()).recordStudentAction(anyLong(), any(), anyLong());
    }

    @Test
    void resendForAnUnknownStudentIsNotFound() {
        assertThrows(StudentNotFoundException.class, () -> service.resendLink(99, 1));
    }

    @Test
    void noticeOfAValidLinkIncludesTheLatestVersion() {
        when(repository.findLink(anyString())).thenReturn(Optional.of(link(null, false)));

        ConsentNoticeResponse notice = service.getNotice("token");

        assertEquals("1.0", notice.noticeVersion());
        assertEquals("Asha", notice.studentName());
    }

    @Test
    void noticeOfAnExpiredLinkIsGoneWithTheExpiryMessage() {
        when(repository.findLink(anyString())).thenReturn(Optional.of(link(null, true)));

        ConsentException error = assertThrows(ConsentException.class, () -> service.getNotice("token"));

        assertEquals(HttpStatus.GONE, error.status());
        assertEquals("This link has expired. Ask for a new one.", error.getMessage());
    }

    @Test
    void noticeOfAnUnknownLinkIsNotFound() {
        when(repository.findLink(anyString())).thenReturn(Optional.empty());

        ConsentException error = assertThrows(ConsentException.class, () -> service.getNotice("token"));

        assertEquals(HttpStatus.NOT_FOUND, error.status());
    }

    @Test
    void agreeingRecordsConsentWithTheNoticeVersionAndTrimmedName() {
        when(repository.findLink(anyString())).thenReturn(Optional.of(link(null, false)));
        when(repository.markUsed(anyString())).thenReturn(true);
        when(repository.insertConsent(7, "Meena Rao", "1.0")).thenReturn(NOW);

        ConsentRecordedResponse recorded = service.recordConsent("token", new ConsentRequest("  Meena Rao "));

        assertEquals("1.0", recorded.noticeVersion());
        assertEquals(NOW, recorded.consentedAt());
    }

    @Test
    void aLinkThatLostTheRaceToBeUsedStoresNothing() {
        when(repository.findLink(anyString())).thenReturn(Optional.of(link(null, false)),
                Optional.of(link(NOW, false)));
        when(repository.markUsed(anyString())).thenReturn(false);

        ConsentException error = assertThrows(ConsentException.class,
                () -> service.recordConsent("token", new ConsentRequest("Meena")));

        assertEquals(HttpStatus.GONE, error.status());
        assertTrue(error.getMessage().contains("already been used"));
        verify(repository, never()).insertConsent(anyLong(), anyString(), anyString());
    }

    @Test
    void withdrawRecordsTheWithdrawal() {
        when(repository.withdraw(7)).thenReturn(true);

        service.withdraw(7, 1);

        verify(repository).withdraw(7);
        verify(auditLog).recordStudentAction(1, AuditAction.CONSENT_WITHDRAWN, 7);
    }

    @Test
    void withdrawWithoutConsentIsAConflict() {
        when(repository.withdraw(7)).thenReturn(false);

        ConsentException error = assertThrows(ConsentException.class, () -> service.withdraw(7, 1));

        assertEquals(HttpStatus.CONFLICT, error.status());
        verify(auditLog, never()).recordStudentAction(anyLong(), any(), anyLong());
    }

    private static ConsentRepository.LinkRow link(Instant usedAt, boolean expired) {
        return new ConsentRepository.LinkRow(7, "Asha", NOW, usedAt, expired);
    }

    @Test
    void consentIsNeededUnlessItIsSwitchedOff() {
        when(repository.hasActiveConsent(7)).thenReturn(false);
        assertFalse(service.hasActiveConsent(7));
        ConsentService off = new ConsentService(repository, sender, auditLog, "https://app.example/consent", false);
        assertTrue(off.hasActiveConsent(7));
    }
}