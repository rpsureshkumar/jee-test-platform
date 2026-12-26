package in.jeeplatform.backend.leaderboard;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.json.JsonTest;
import tools.jackson.databind.ObjectMapper;

@JsonTest
class LeaderboardRowJsonTest {

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void leaderboardResponseHoldsNoEmailOrParentFields() throws Exception {
        List<LeaderboardRow> rows = List.of(
                new LeaderboardRow(1, "Asha", 90, true),
                new LeaderboardRow(2, "asha.parent@example.com", 80, false));

        String json = objectMapper.writeValueAsString(rows);

        assertThat(json).doesNotContain("@").doesNotContainIgnoringCase("email")
                .doesNotContainIgnoringCase("parent");
    }
}
