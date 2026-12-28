package in.jeeplatform.backend.testclock;

import java.time.Instant;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Under /api/admin, so the admin role check covers it. Registered only with the "test-clock" profile. */
@RestController
@RequestMapping("/api/admin/test-clock")
class TestClockController {

    record Move(@NotNull Instant instant) {
    }

    record Now(Instant instant) {
    }

    private final MovableClock clock;

    TestClockController(MovableClock clock) {
        this.clock = clock;
    }

    @GetMapping
    Now now() {
        return new Now(clock.instant());
    }

    @PostMapping
    Now move(@Valid @RequestBody Move move) {
        clock.moveTo(move.instant());
        return now();
    }
}
