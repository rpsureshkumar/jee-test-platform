package in.jeeplatform.backend.progress;

import java.math.BigDecimal;

public record WeakChapter(String subject, String chapter, int questionsSeen, int correctCount,
        BigDecimal accuracyPercentage) {
}
