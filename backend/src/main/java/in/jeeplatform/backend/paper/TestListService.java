package in.jeeplatform.backend.paper;

import java.util.List;

import org.springframework.stereotype.Service;

@Service
public class TestListService {

    private final TestListRepository repository;

    TestListService(TestListRepository repository) {
        this.repository = repository;
    }

    /** Without a kind the full papers are listed, the only kind students take as a whole. */
    public List<TestSummaryResponse> findTests(TestKind kind) {
        return repository.findByKind(kind == null ? TestKind.FULL_PAPER : kind);
    }
}
