package in.jeeplatform.backend.student;

import java.util.List;
import java.util.Locale;

import in.jeeplatform.backend.audit.AuditAction;
import in.jeeplatform.backend.audit.AuditLogService;
import in.jeeplatform.backend.consent.ConsentService;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class StudentService {

    private static final String EMAIL_IN_USE_MESSAGE = "That email is already used by another account";

    private final StudentRepository students;
    private final TemporaryPasswordGenerator passwordGenerator;
    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();
    private final ConsentService consentService;
    private final AuditLogService auditLog;
    private final int maxActiveStudents;

    StudentService(StudentRepository students, TemporaryPasswordGenerator passwordGenerator,
            ConsentService consentService, AuditLogService auditLog,
            @Value("${app.students.max-active:5}") int maxActiveStudents) {
        this.students = students;
        this.passwordGenerator = passwordGenerator;
        this.consentService = consentService;
        this.auditLog = auditLog;
        this.maxActiveStudents = maxActiveStudents;
    }

    public List<StudentResponse> findStudents() {
        return students.findAll();
    }

    @Transactional
    public StudentWithPasswordResponse addStudent(StudentRequest request, long adminId) {
        students.lockStudentCount();
        if (students.countActive() >= maxActiveStudents) {
            throw new StudentConflictException("You already have " + maxActiveStudents + " active students");
        }
        String email = normaliseEmail(request.email());
        requireFreeEmail(email, 0);
        String temporaryPassword = passwordGenerator.generate();
        long accountId;
        try {
            accountId = students.insertAccount(request, email, passwordEncoder.encode(temporaryPassword));
        } catch (DuplicateKeyException duplicate) {
            // Another request took the email between the check above and the insert.
            throw new StudentConflictException(EMAIL_IN_USE_MESSAGE);
        }
        students.insertStudent(accountId, request);
        students.assignFreePlan(accountId);
        consentService.sendLinkForNewStudent(accountId);
        auditLog.recordStudentAction(adminId, AuditAction.STUDENT_ADDED, accountId);
        return new StudentWithPasswordResponse(requireStudent(accountId), temporaryPassword);
    }

    @Transactional
    public StudentResponse updateStudent(long id, StudentRequest request, long adminId) {
        requireStudent(id);
        String email = normaliseEmail(request.email());
        requireFreeEmail(email, id);
        students.updateAccount(id, email, request.displayName());
        students.updateStudent(id, request);
        auditLog.recordStudentAction(adminId, AuditAction.STUDENT_EDITED, id);
        return requireStudent(id);
    }

    @Transactional
    public TemporaryPasswordResponse resetPassword(long id, long adminId) {
        requireStudent(id);
        String temporaryPassword = passwordGenerator.generate();
        students.updatePassword(id, passwordEncoder.encode(temporaryPassword));
        // Only the action and student id are logged, never the password.
        auditLog.recordStudentAction(adminId, AuditAction.PASSWORD_RESET, id);
        return new TemporaryPasswordResponse(temporaryPassword);
    }

    @Transactional
    public StudentResponse disableStudent(long id, long adminId) {
        requireStudent(id);
        students.disable(id);
        auditLog.recordStudentAction(adminId, AuditAction.STUDENT_DISABLED, id);
        return requireStudent(id);
    }

    /**
     * Erases the student's personal data. The consent record stays, without the parent's name, as proof that
     * consent was given.
     */
    @Transactional
    public void deleteStudent(long id, String confirmationEmail, long adminId) {
        StudentResponse student = requireStudent(id);
        if (confirmationEmail == null || !student.email().equalsIgnoreCase(confirmationEmail.trim())) {
            throw new StudentConfirmationException();
        }
        students.removeNameFromConsents(id);
        students.deleteSignInFailures(student.email());
        students.deleteAccount(id);
        auditLog.recordStudentAction(adminId, AuditAction.STUDENT_DELETED, id);
    }

    private StudentResponse requireStudent(long id) {
        return students.findById(id).orElseThrow(StudentNotFoundException::new);
    }

    private void requireFreeEmail(String email, long ownAccountId) {
        if (students.emailInUse(email, ownAccountId)) {
            throw new StudentConflictException(EMAIL_IN_USE_MESSAGE);
        }
    }

    private static String normaliseEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
