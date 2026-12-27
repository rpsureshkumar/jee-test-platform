package in.jeeplatform.backend.paper;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import in.jeeplatform.backend.paper.PaperRepository.PlannedSection;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/** Turns each past paper's marking-scheme file into a full-paper test, once every question of it is approved. */
@Service
public class PaperBuildService {

    static final int DURATION_MINUTES = 180;

    private static final Logger LOG = LoggerFactory.getLogger(PaperBuildService.class);
    private static final String SCHEME_FILE_NAME = "marking-scheme.yaml";
    // papers/<exam>/<year>/<paper>/marking-scheme.yaml
    private static final int SCHEME_FILE_DEPTH = 4;

    private final PaperDefinitionReader reader;
    private final PaperRepository repository;

    PaperBuildService(PaperDefinitionReader reader, PaperRepository repository) {
        this.reader = reader;
        this.repository = repository;
    }

    /** Safe to run again: a paper that is already built is left as it is, so stored tests keep their questions. */
    public PaperBuildSummary buildAll(Path bankRoot) {
        List<Path> files;
        try {
            files = listSchemeFiles(bankRoot.resolve("papers"));
        } catch (IOException | RuntimeException unreadable) {
            LOG.warn("Paper folder cannot be read: {}", unreadable.toString());
            return new PaperBuildSummary(0, 0, List.of("The papers folder cannot be read"));
        }
        Counts counts = new Counts();
        for (Path file : files) {
            String name = bankRoot.relativize(file).toString().replace('\\', '/');
            try {
                buildOne(reader.read(file), counts);
            } catch (InvalidPaperFileException invalid) {
                counts.problems.add(name + ": " + invalid.getMessage());
            } catch (IOException | RuntimeException unexpected) {
                LOG.warn("Paper {} failed to build", name, unexpected);
                counts.problems.add(name + " could not be built");
            }
        }
        LOG.info("Paper build: {} built, {} unchanged, {} not built", counts.built, counts.unchanged,
                counts.problems.size());
        return new PaperBuildSummary(counts.built, counts.unchanged, counts.problems);
    }

    private void buildOne(PaperDefinition paper, Counts counts) {
        if (repository.fullPaperExists(paper.title())) {
            counts.unchanged++;
            return;
        }
        Map<String, Map<Integer, Long>> rows = repository.findApprovedQuestionRows(paper);
        int missing = countMissing(paper, rows);
        if (missing > 0) {
            counts.problems.add(paper.shortLabel() + " is missing " + missing + " approved question"
                    + (missing == 1 ? "" : "s"));
            return;
        }
        Long adminId = repository.findFirstAdminId().orElse(null);
        if (adminId == null) {
            counts.problems.add(paper.shortLabel() + " is not built because there is no admin account to own it");
            return;
        }
        repository.insertPaper(paper, adminId, planSections(paper, rows));
        counts.built++;
    }

    private int countMissing(PaperDefinition paper, Map<String, Map<Integer, Long>> rows) {
        int perSubject = paper.questionsPerSubject();
        int missing = 0;
        for (String subject : paper.subjects()) {
            Map<Integer, Long> subjectRows = rows.getOrDefault(subject, Map.of());
            for (int number = 1; number <= perSubject; number++) {
                if (!subjectRows.containsKey(number)) {
                    missing++;
                }
            }
        }
        return missing;
    }

    // Subjects in paper order; inside a subject the sections take the questions in number order, as printed.
    private List<PlannedSection> planSections(PaperDefinition paper, Map<String, Map<Integer, Long>> rows) {
        List<PlannedSection> planned = new ArrayList<>();
        for (String subject : paper.subjects()) {
            int nextNumber = 1;
            for (PaperDefinition.SectionRule rule : paper.sections()) {
                List<Long> questionRowIds = new ArrayList<>();
                for (int offset = 0; offset < rule.questions(); offset++) {
                    questionRowIds.add(rows.get(subject).get(nextNumber++));
                }
                planned.add(new PlannedSection(subject, subject + " Section " + rule.number(), rule.scheme(),
                        questionRowIds));
            }
        }
        return planned;
    }

    private List<Path> listSchemeFiles(Path papersRoot) throws IOException {
        if (!Files.isDirectory(papersRoot)) {
            return List.of();
        }
        try (Stream<Path> paths = Files.walk(papersRoot, SCHEME_FILE_DEPTH)) {
            return paths.filter(Files::isRegularFile)
                    .filter(path -> path.getFileName().toString().equals(SCHEME_FILE_NAME))
                    .sorted()
                    .toList();
        }
    }

    private static final class Counts {
        int built;
        int unchanged;
        final List<String> problems = new ArrayList<>();
    }
}
