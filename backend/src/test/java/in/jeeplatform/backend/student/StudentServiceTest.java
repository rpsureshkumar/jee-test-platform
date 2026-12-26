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

import in.jeeplatform.backend.consent.ConsentService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

class StudentServiceTest {

    private StudentRepository repository;
    private ConsentService consentService;
    private StudentService service;

    @BeforeEach
    void setUp() {
        repository = mock(StudentRepository.class);
        consentService = mock(ConsentService.class);
        service = new StudentService(repository, new TemporaryPasswordGenerator(), consentService, 5);
    }

    @Test
    void addsStudentOnFreePlanWithTemporaryPasswordWhenUnderTheLimit() {
        when(repository.countActive()).thenReturn(4);
        when(repository.insertAccount(any(), eq("asha@example.com"), anyString())).thenReturn(7L);
        when(repository.findById(7L)).thenReturn(Optional.of(student(7, "free")));

        StudentWithPasswordResponse created = service.addStudent(request());

        assertEquals("free", created.student().plan());
        assertEquals(12, created.temporaryPassword().length());
        verify(repository).assignFreePlan(7L);
    }

    @Test
    void sendsTheConsentLinkWhenAStudentIsAdded() {
        when(repository.insertAccount(any(), anyString(), anyString())).thenReturn(7L);
        when(repository.findById(7L)).thenReturn(Optional.of(student(7, "free")));

        service.addStudent(request());

        verify(consentService).sendLinkForNewStudent(7L);
    }

    @Test
    void storesOnlyAHashOfTheTemporaryPassword() {
        when(repository.insertAccount(any(), anyString(), anyString())).thenReturn(7L);
        when(repository.findById(7L)).thenReturn(Optional.of(student(7, "free")));

        StudentWithPasswordResponse created = service.addStudent(request());

        org.mockito.ArgumentCaptor<String> hash = org.mockito.ArgumentCaptor.forClass(String.class);
        verify(repository).insertAccount(any(), anyString(), hash.capture());
        assertTrue(new BCryptPasswordEncoder().matches(created.temporaryPassword(), hash.getValue()));
    }

    @Test
    void refusesTheSixthActiveStudent() {
        when(repository.countActive()).thenReturn(5);

        StudentConflictException error = assertThrows(StudentConflictException.class,
                () -> service.addStudent(request()));

        assertEquals("You already have 5 active students", error.getMessage());
        verify(repository, never()).insertAccount(any(), anyString(), anyString());
    }

    @Test
    void refusesAnEmailAlreadyUsedByAnotherAccount() {
        when(repository.emailInUse("asha@example.com", 0)).thenReturn(true);

        assertThrows(StudentConflictException.class, () -> service.addStudent(request()));
    }

    @Test
    void updateOfUnknownStudentIsNotFound() {
        when(repository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(StudentNotFoundException.class, () -> service.updateStudent(99, request()));
    }

    @Test
    void updateKeepsOwnEmailAllowed() {
        when(repository.findById(7L)).thenReturn(Optional.of(student(7, "free")));

        service.updateStudent(7, request());

        verify(repository).emailInUse("asha@example.com", 7);
        verify(repository).updateStudent(eq(7L), any());
    }

    @Test
    void resetPasswordReturnsNewPasswordAndStoresItsHash() {
        when(repository.findById(7L)).thenReturn(Optional.of(student(7, "free")));

        TemporaryPasswordResponse reset = service.resetPassword(7);

        org.mockito.ArgumentCaptor<String> hash = org.mockito.ArgumentCaptor.forClass(String.class);
        verify(repository).updatePassword(anyLong(), hash.capture());
        assertTrue(new BCryptPasswordEncoder().matches(reset.temporaryPassword(), hash.getValue()));
    }

    @Test
    void disableMarksTheStudentDisabled() {
        when(repository.findById(7L)).thenReturn(Optional.of(student(7, "free")));

        service.disableStudent(7);

        verify(repository).disable(7L);
    }

    private static StudentRequest request() {
        return new StudentRequest("Asha Rao", "Asha@Example.com", TargetExam.MAIN, 2027, "Meena Rao",
                "meena@example.com", null, null);
    }

    private static StudentResponse student(long id, String plan) {
        return new StudentResponse(id, "Asha Rao", "asha@example.com", TargetExam.MAIN, 2027, "Meena Rao",
                "meena@example.com", null, "ACTIVE", plan, true, false, false);
    }
}
