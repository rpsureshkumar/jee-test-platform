package in.jeeplatform.backend.progress;

import java.math.BigDecimal;

public record SubjectScorePoint(String subject, BigDecimal marks, BigDecimal maxMarks, BigDecimal percentage) {
}
