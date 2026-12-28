package in.jeeplatform.backend.livetest;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class LiveTestService {

    static final ZoneId ADMIN_ZONE = ZoneId.of("Asia/Kolkata");

    private static final Duration RECENTLY_ENDED_WINDOW = Duration.ofDays(7);

    private final LiveTestRepository repository;
    private final Clock clock;

    LiveTestService(LiveTestRepository repository, Clock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    @Transactional
    public LiveTestResponse schedule(long adminId, LiveTestRequest request) {
        validate(request);
        long id = repository.insert(request.testId(), request.title().trim(), request.startTime().toInstant(),
                request.endTime().toInstant(), adminId);
        return get(id);
    }

    @Transactional(readOnly = true)
    public List<LiveTestResponse> list() {
        return repository.findAll().stream().map(this::toResponse).toList();
    }

    // Recently ended tests stay in the list so the home page can tell a student which one they missed.
    @Transactional(readOnly = true)
    public UpcomingLiveTestsResponse findUpcoming(long studentId) {
        Instant now = clock.instant();
        Map<Long, Long> attemptIds = repository.findAttemptIdsByLiveTest(studentId);
        List<UpcomingLiveTestsResponse.Entry> entries = repository.findEndingAfter(now.minus(RECENTLY_ENDED_WINDOW))
                .stream()
                .map(record -> new UpcomingLiveTestsResponse.Entry(record.id(), record.title(),
                        record.durationMinutes(), inAdminZone(record.startsAt()), inAdminZone(record.endsAt()),
                        statusAt(record, now), attemptIds.containsKey(record.id()), attemptIds.get(record.id())))
                .toList();
        return new UpcomingLiveTestsResponse(inAdminZone(now), entries);
    }

    @Transactional(readOnly = true)
    public LiveTestResponse get(long id) {
        return toResponse(find(id));
    }

    @Transactional
    public LiveTestResponse update(long id, LiveTestRequest request) {
        requireNotStarted(find(id));
        validate(request);
        repository.update(id, request.testId(), request.title().trim(), request.startTime().toInstant(),
                request.endTime().toInstant());
        return get(id);
    }

    @Transactional
    public void delete(long id) {
        requireNotStarted(find(id));
        repository.delete(id);
    }

    private LiveTestRecord find(long id) {
        return repository.findById(id).orElseThrow(
                () -> new LiveTestException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Live test not found"));
    }

    // Once students may have started, changing the window would change the time they were promised.
    private void requireNotStarted(LiveTestRecord liveTest) {
        if (!liveTest.startsAt().isAfter(clock.instant())) {
            throw new LiveTestException(HttpStatus.CONFLICT, "LIVE_TEST_STARTED",
                    "The test has already started and can no longer be changed");
        }
    }

    private void validate(LiveTestRequest request) {
        int durationMinutes = repository.findTestDuration(request.testId()).orElseThrow(
                () -> invalid("Test not found"));
        Instant start = request.startTime().toInstant();
        Instant end = request.endTime().toInstant();
        if (!start.isAfter(clock.instant())) {
            throw invalid("The start time must be in the future");
        }
        if (!end.isAfter(start)) {
            throw invalid("The end time must be after the start time");
        }
        if (Duration.between(start, end).compareTo(Duration.ofMinutes(durationMinutes)) < 0) {
            throw invalid("The window is shorter than the test duration");
        }
    }

    private static LiveTestException invalid(String message) {
        return new LiveTestException(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", message);
    }

    private LiveTestResponse toResponse(LiveTestRecord record) {
        Instant now = clock.instant();
        return new LiveTestResponse(record.id(), record.testId(), record.testKind(), record.durationMinutes(),
                record.title(), inAdminZone(record.startsAt()), inAdminZone(record.endsAt()),
                statusAt(record, now), record.invitedStudentCount());
    }

    private static String statusAt(LiveTestRecord record, Instant now) {
        return now.isBefore(record.startsAt()) ? "SCHEDULED" : now.isBefore(record.endsAt()) ? "LIVE" : "ENDED";
    }

    private static OffsetDateTime inAdminZone(Instant instant) {
        return instant.atZone(ADMIN_ZONE).toOffsetDateTime();
    }
}
