package in.jeeplatform.backend.student;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import in.jeeplatform.backend.audit.AuditAction;
import in.jeeplatform.backend.audit.AuditLogService;
import in.jeeplatform.backend.consent.ConsentService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

class StudentServiceTest {

    private static final long ADMIN_ID = 1L;

    private StudentRepository repository;
    private ConsentService consentService;
    private AuditLogService auditLog;
    private StudentService service;

    @BeforeEach
    void setUp() {
        repository = mock(StudentRepository.class);
        consentService = mock(ConsentService.class);
        auditLog = mock(AuditLogService.class);
        service = new StudentService(repository, new TemporaryPasswordGenerator(), consentService, auditLog, 5);
    }

    @Test
    void addsStudentOnFreePlanWithTemporaryPasswordWhenUnderTheLimit() {
        when(repository.countActive()).thenReturn(4);
        when(repository.insertAccount(any(), eq("asha@example.com"), anyString())).thenReturn(7L);
        when(repository.findById(7L)).thenReturn(Optional.of(student(7, "free")));

        StudentWithPasswordResponse created = service.addStudent(request(), ADMIN_ID);

        assertEquals("free", created.student().plan());
        assertEquals(12, created.temporaryPassword().length());
        verify(repository).assignFreePlan(7L);
    }

    @Test
    void sendsTheConsentLinkWhenAStudentIsAdded() {
        when(repository.insertAccount(any(), anyString(), anyString())).thenReturn(7L);
        when(repository.findById(7L)).thenReturn(Optional.of(student(7, "free")));

        service.addStudent(request(), ADMIN_ID);

        verify(consentService).sendLinkForNewStudent(7L);
        verify(auditLog).recordStudentAction(ADMIN_ID, AuditAction.STUDENT_ADDED, 7L);
    }

    @Test
    void storesOnlyAHashOfTheTemporaryPassword() {
        when(repository.insertAccount(any(), anyString(), anyString())).thenReturn(7L);
        when(repository.findById(7L)).thenReturn(Optional.of(student(7, "free")));

        StudentWithPasswordResponse created = service.addStudent(request(), ADMIN_ID);

        org.mockito.ArgumentCaptor<String> hash = org.mockito.ArgumentCaptor.forClass(String.class);
        verify(repository).insertAccount(any(), anyString(), hash.capture());
        assertTrue(new BCryptPasswordEncoder().matches(created.temporaryPassword(), hash.getValue()));
    }

    @Test
    void refusesTheSixthActiveStudent() {
        when(repository.countActive()).thenReturn(5);

        StudentConflictException error = assertThrows(StudentConflictException.class,
                () -> service.addStudent(request(), ADMIN_ID));

        assertEquals("You already have 5 active students", error.getMessage());
        verify(repository, never()).insertAccount(any(), anyString(), anyString());
    }

    @Test
    void refusesAnEmailAlreadyUsedByAnotherAccount() {
        when(repository.emailInUse("asha@example.com", 0)).thenReturn(true);

        assertThrows(StudentConflictException.class, () -> service.addStudent(request(), ADMIN_ID));
    }

    @Test
    void updateOfUnknownStudentIsNotFound() {
        when(repository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(StudentNotFoundException.class, () -> service.updateStudent(99, request(), ADMIN_ID));
    }

    @Test
    void updateKeepsOwnEmailAllowed() {
        when(repository.findById(7L)).thenReturn(Optional.of(student(7, "free")));

        service.updateStudent(7, request(), ADMIN_ID);

        verify(repository).emailInUse("asha@example.com", 7);
        verify(repository).updateStudent(eq(7L), any());
        verify(auditLog).recordStudentAction(ADMIN_ID, AuditAction.STUDENT_EDITED, 7L);
    }

    @Test
    void resetPasswordReturnsNewPasswordAndStoresItsHash() {
        when(repository.findById(7L)).thenReturn(Optional.of(student(7, "free")));

        TemporaryPasswordResponse reset = service.resetPassword(7, ADMIN_ID);

        org.mockito.ArgumentCaptor<String> hash = org.mockito.ArgumentCaptor.forClass(String.class);
        verify(repository).updatePassword(anyLong(), hash.capture());
        assertTrue(new BCryptPasswordEncoder().matches(reset.temporaryPassword(), hash.getValue()));
        verify(auditLog).recordStudentAction(ADMIN_ID, AuditAction.PASSWORD_RESET, 7L);
    }

    @Test
    void disableMarksTheStudentDisabled() {
        when(repository.findById(7L)).thenReturn(Optional.of(student(7, "free")));

        service.disableStudent(7, ADMIN_ID);

        verify(repository).disable(7L);
        verify(auditLog).recordStudentAction(ADMIN_ID, AuditAction.STUDENT_DISABLED, 7L);
    }

    @Test
    void deleteErasesTheStudentAndWritesTheAuditEntry() {
        when(repository.findById(7L)).thenReturn(Optional.of(student(7, "free")));

        service.deleteStudent(7, " Asha@Example.com ", 1);

        verify(repository).removeNameFromConsents(7L);
        verify(repository).deleteSignInFailures("asha@example.com");
        verify(repository).deleteAccount(7L);
        verify(auditLog).recordStudentAction(1L, AuditAction.STUDENT_DELETED, 7L);
    }

    @Test
    void deleteWithWrongOrMissingEmailChangesNothing() {
        when(repository.findById(7L)).thenReturn(Optional.of(student(7, "free")));

        assertThrows(StudentConfirmationException.class, () -> service.deleteStudent(7, "other@example.com", 1));
        assertThrows(StudentConfirmationException.class, () -> service.deleteStudent(7, null, 1));

        verify(repository, never()).deleteAccount(anyLong());
    }

    @Test
    void deleteOfUnknownStudentIsNotFound() {
        when(repository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(StudentNotFoundException.class, () -> service.deleteStudent(99, "a@example.com", 1));
    }

    private static StudentRequest request() {
        return new StudentRequest("Asha Rao", "Asha@Example.com", TargetExam.MAIN, 2027, "Meena Rao",
                "meena@example.com", null, null);
    }

    private static StudentResponse student(long id, String plan) {
        return new StudentResponse(id, "Asha Rao", "asha@example.com", TargetExam.MAIN, 2027, "Meena Rao",
                "meena@example.com", null, "ACTIVE", plan, true, false, false, "WAITING", null);
    }
}
