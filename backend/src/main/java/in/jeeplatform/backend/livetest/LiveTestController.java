package in.jeeplatform.backend.livetest;

import java.util.List;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

import in.jeeplatform.backend.auth.NotSignedInException;
import in.jeeplatform.backend.auth.SessionUserAccess;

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

@RestController
@RequestMapping("/api/admin/live-tests")
public class LiveTestController {

    private final LiveTestService liveTestService;

    LiveTestController(LiveTestService liveTestService) {
        this.liveTestService = liveTestService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public LiveTestResponse schedule(@Valid @RequestBody LiveTestRequest request, HttpServletRequest http) {
        long adminId = SessionUserAccess.find(http).orElseThrow(NotSignedInException::new).id();
        return liveTestService.schedule(adminId, request);
    }

    @GetMapping
    public List<LiveTestResponse> list() {
        return liveTestService.list();
    }

    @GetMapping("/{id}")
    public LiveTestResponse get(@PathVariable long id) {
        return liveTestService.get(id);
    }

    @PutMapping("/{id}")
    public LiveTestResponse update(@PathVariable long id, @Valid @RequestBody LiveTestRequest request) {
        return liveTestService.update(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable long id) {
        liveTestService.delete(id);
    }
}
