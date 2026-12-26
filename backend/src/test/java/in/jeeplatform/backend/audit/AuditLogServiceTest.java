package in.jeeplatform.backend.audit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class AuditLogServiceTest {

    private AuditLogRepository repository;
    private AuditLogService service;

    @BeforeEach
    void setUp() {
        repository = mock(AuditLogRepository.class);
        service = new AuditLogService(repository);
    }

    @Test
    void recordsAStudentActionWithActorActionAndStudentId() {
        service.recordStudentAction(1, AuditAction.PASSWORD_RESET, 7);

        verify(repository).insert(1, "PASSWORD_RESET", "STUDENT", 7);
    }

    @Test
    void readsFiftyEntriesPerPageStartingAtTheRequestedPage() {
        when(repository.findPage(50, 100)).thenReturn(List.of());
        when(repository.count()).thenReturn(120L);

        AuditLogPageResponse page = service.findPage(2);

        assertEquals(2, page.page());
        assertEquals(50, page.pageSize());
        assertEquals(120, page.total());
    }

    @Test
    void aNegativePageIsTreatedAsTheFirst() {
        when(repository.findPage(50, 0)).thenReturn(List.of());

        assertEquals(0, service.findPage(-3).page());
    }
}
