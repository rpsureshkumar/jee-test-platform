package in.jeeplatform.backend.student;

import java.util.List;

import in.jeeplatform.backend.auth.NotSignedInException;
import in.jeeplatform.backend.auth.SessionUserAccess;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Admin-only; the role check is done for the whole /api/admin prefix by AdminAccessFilter. */
@RestController
@RequestMapping("/api/admin/students")
public class StudentController {

    private final StudentService studentService;

    StudentController(StudentService studentService) {
        this.studentService = studentService;
    }

    @GetMapping
    public List<StudentResponse> list() {
        return studentService.findStudents();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public StudentWithPasswordResponse add(@Valid @RequestBody StudentRequest request, HttpServletRequest httpRequest) {
        return studentService.addStudent(request, adminId(httpRequest));
    }

    @PutMapping("/{id}")
    public StudentResponse update(@PathVariable long id, @Valid @RequestBody StudentRequest request,
            HttpServletRequest httpRequest) {
        return studentService.updateStudent(id, request, adminId(httpRequest));
    }

    @PostMapping("/{id}/reset-password")
    public TemporaryPasswordResponse resetPassword(@PathVariable long id, HttpServletRequest httpRequest) {
        return studentService.resetPassword(id, adminId(httpRequest));
    }

    @PostMapping("/{id}/disable")
    public StudentResponse disable(@PathVariable long id, HttpServletRequest httpRequest) {
        return studentService.disableStudent(id, adminId(httpRequest));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable long id, @RequestBody(required = false) StudentDeleteRequest request,
            HttpServletRequest httpRequest) {
        studentService.deleteStudent(id, request == null ? null : request.email(), adminId(httpRequest));
    }

    private static long adminId(HttpServletRequest httpRequest) {
        return SessionUserAccess.find(httpRequest).orElseThrow(NotSignedInException::new).id();
    }
}
