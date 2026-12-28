package in.jeeplatform.backend.scoring;

import java.math.BigDecimal;

public record QuestionScore(ScoreOutcome outcome, BigDecimal marks) {
}
