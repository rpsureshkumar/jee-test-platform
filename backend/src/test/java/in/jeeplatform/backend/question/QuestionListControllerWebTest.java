package in.jeeplatform.backend.question;

import static org.hamcrest.Matchers.hasSize;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Collections;
import java.util.List;

import in.jeeplatform.backend.error.GlobalExceptionHandler;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

/** Request mapping, parameter validation and error bodies, without a database; access rules are in the full test. */
class QuestionListControllerWebTest {

    private final QuestionQueryService service = mock(QuestionQueryService.class);
    private final MockMvc mockMvc = MockMvcBuilders.standaloneSetup(new QuestionListController(service))
            .setControllerAdvice(new GlobalExceptionHandler())
            .build();

    @Test
    void thePhysicsFilterReachesTheServiceAndThePageIsReturned() throws Exception {
        QuestionFilter physics = new QuestionFilter("Physics", null, null, null, null, null);
        QuestionSummaryResponse summary = new QuestionSummaryResponse(1, "q1", "JEE Main", 2024, "Physics",
                "optics", "lenses", "easy", "single", "approved", "Stem");
        when(service.findPage(physics, 1)).thenReturn(
                new QuestionPageResponse(Collections.nCopies(20, summary), 1, 20, 60, List.of()));

        mockMvc.perform(get("/api/admin/questions?subject=Physics"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.questions", hasSize(20)))
                .andExpect(jsonPath("$.total").value(60));
    }

    @Test
    void anUnknownIdReturns404WithQuestionNotFound() throws Exception {
        when(service.findDetail(999999L)).thenThrow(new QuestionNotFoundException());

        mockMvc.perform(get("/api/admin/questions/999999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Question not found"));
    }

    @Test
    void aPageBelowOneReturns400() throws Exception {
        mockMvc.perform(get("/api/admin/questions?page=0"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.message").value("Page must be 1 or more"));
    }

    @Test
    void aNonNumericYearReturns400() throws Exception {
        mockMvc.perform(get("/api/admin/questions?year=abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
    }
}
