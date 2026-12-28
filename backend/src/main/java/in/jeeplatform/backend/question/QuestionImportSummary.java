package in.jeeplatform.backend.question;

import java.util.List;

import in.jeeplatform.backend.paper.PaperBuildSummary;
import in.jeeplatform.backend.scoring.RescoreSummary;

/**
 * Outcome of one import run. "skipped" counts files that are not approved or published yet; they are listed in
 * skippedFiles so the admin can see which ones, and failures lists files that are invalid. "papers" is the result
 * of building full papers from the questions now in the bank. "rescore" tells how many submitted attempts were
 * re-scored because a key changed, with the message "N attempt(s) could not be re-scored" when some failed.
 */
public record QuestionImportSummary(int imported, int unchanged, int skipped, int failed,
        List<ImportIssue> skippedFiles, List<ImportIssue> failures, PaperBuildSummary papers,
        RescoreSummary rescore) {
}
