package in.jeeplatform.backend.question;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

import in.jeeplatform.backend.paper.PaperBuildService;
import in.jeeplatform.backend.paper.PaperBuildSummary;
import in.jeeplatform.backend.scoring.RescoreService;
import in.jeeplatform.backend.scoring.RescoreSummary;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.SafeConstructor;
import org.yaml.snakeyaml.error.YAMLException;

@Service
public class QuestionImportService {

    private static final Logger LOG = LoggerFactory.getLogger(QuestionImportService.class);
    // Question files sit at <subject>/<chapter>/<id>.yaml, below the bank root.
    private static final int QUESTION_FILE_DEPTH = 3;
    private static final int MAX_YAML_BYTES = 256 * 1024;

    private final QuestionBankProperties properties;
    private final QuestionFileParser parser;
    private final QuestionRepository questionRepository;
    private final PaperBuildService paperBuildService;
    private final RescoreService rescoreService;

    QuestionImportService(QuestionBankProperties properties, QuestionFileParser parser,
            QuestionRepository questionRepository, PaperBuildService paperBuildService,
            RescoreService rescoreService) {
        this.rescoreService = rescoreService;
        this.properties = properties;
        this.parser = parser;
        this.questionRepository = questionRepository;
        this.paperBuildService = paperBuildService;
    }

    /** One run at a time, so the startup import and an admin request cannot add the same version twice. */
    public synchronized QuestionImportSummary importAll() {
        Path root = Path.of(properties.path()).toAbsolutePath().normalize();
        RunResult result = new RunResult();
        SyllabusChapters syllabus;
        List<Path> files;
        try {
            syllabus = SyllabusChapters.load(root);
            files = listQuestionFiles(root);
        } catch (IOException | RuntimeException unreadable) {
            LOG.warn("Question bank at {} cannot be read: {}", root, unreadable.toString());
            result.failures.add(new ImportIssue(root.toString(), "question bank cannot be read"));
            return result.toSummary(PaperBuildSummary.none(), RescoreSummary.none());
        }
        Set<String> seenIds = new HashSet<>();
        for (Path file : files) {
            String name = root.relativize(file).toString().replace('\\', '/');
            try {
                importFile(root, file, syllabus, seenIds, result);
            } catch (InvalidQuestionFileException invalid) {
                result.failures.add(new ImportIssue(name, invalid.getMessage()));
            } catch (IOException | RuntimeException unexpected) {
                LOG.warn("Question file {} failed to import", name, unexpected);
                result.failures.add(new ImportIssue(name, "file cannot be read or stored"));
            }
        }
        // Built after the files are stored, so a paper completed by this very import is built in the same run.
        // Re-scored last, once every changed key is stored, so each attempt is scored once against the final keys.
        QuestionImportSummary summary = result.toSummary(paperBuildService.buildAll(root),
                rescoreService.rescore(result.keyChanges));
        LOG.info("Question import: {} imported, {} unchanged, {} skipped, {} failed", summary.imported(),
                summary.unchanged(), summary.skipped(), summary.failed());
        return summary;
    }

    private void importFile(Path root, Path file, SyllabusChapters syllabus, Set<String> seenIds, RunResult result)
            throws IOException {
        String name = root.relativize(file).toString().replace('\\', '/');
        byte[] content = Files.readAllBytes(file);
        if (content.length > MAX_YAML_BYTES) {
            throw new InvalidQuestionFileException("file is larger than " + MAX_YAML_BYTES + " bytes");
        }
        Map<String, Object> document = readDocument(content);
        String status = parser.readStatus(document);
        if (!QuestionFileParser.IMPORTABLE_STATUSES.contains(status)) {
            result.skipped.add(new ImportIssue(name, "status is " + status + ", not approved"));
            return;
        }
        ParsedQuestion question = parser.parse(document, syllabus);
        if (!seenIds.add(question.questionId())) {
            throw new InvalidQuestionFileException("id " + question.questionId() + " is used by another file");
        }
        checkMediaFiles(root, question);
        String version = sha256(content);
        if (version.equals(questionRepository.findCurrentVersion(question.questionId()))) {
            result.unchanged++;
            return;
        }
        questionRepository.findKeyChangeReason(question)
                .ifPresent(reason -> result.keyChanges.put(question.questionId(), reason));
        questionRepository.save(question, version);
        result.imported++;
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> readDocument(byte[] content) throws IOException {
        LoaderOptions options = new LoaderOptions();
        options.setAllowDuplicateKeys(false);
        options.setMaxAliasesForCollections(10);
        try (Reader reader = new InputStreamReader(new ByteArrayInputStream(content), StandardCharsets.UTF_8)) {
            Object loaded = new Yaml(new SafeConstructor(options)).load(reader);
            if (!(loaded instanceof Map<?, ?>)) {
                throw new InvalidQuestionFileException("file is not a YAML mapping");
            }
            return (Map<String, Object>) loaded;
        } catch (YAMLException malformed) {
            throw new InvalidQuestionFileException("file is not valid YAML");
        }
    }

    // A media path from a file must stay inside the bank and point at a real file.
    private void checkMediaFiles(Path root, ParsedQuestion question) {
        for (ParsedQuestion.MediaReference media : question.media()) {
            Path resolved = root.resolve(media.file()).normalize();
            if (!resolved.startsWith(root) || !Files.isRegularFile(resolved)) {
                throw new InvalidQuestionFileException("media file " + media.file() + " does not exist");
            }
        }
    }

    private List<Path> listQuestionFiles(Path root) throws IOException {
        try (Stream<Path> paths = Files.walk(root, QUESTION_FILE_DEPTH)) {
            return paths.filter(path -> root.relativize(path).getNameCount() == QUESTION_FILE_DEPTH)
                    .filter(Files::isRegularFile)
                    .filter(path -> path.getFileName().toString().matches(".*\\.ya?ml"))
                    .sorted()
                    .toList();
        }
    }

    private String sha256(byte[] content) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(content));
        } catch (NoSuchAlgorithmException missing) {
            throw new IllegalStateException(missing);
        }
    }

    private static final class RunResult {
        int imported;
        int unchanged;
        final List<ImportIssue> skipped = new ArrayList<>();
        final List<ImportIssue> failures = new ArrayList<>();
        final Map<String, String> keyChanges = new LinkedHashMap<>();

        QuestionImportSummary toSummary(PaperBuildSummary papers, RescoreSummary rescore) {
            return new QuestionImportSummary(imported, unchanged, skipped.size(), failures.size(), skipped, failures,
                    papers, rescore);
        }
    }
}
