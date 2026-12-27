package in.jeeplatform.backend.paper;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.springframework.stereotype.Component;
import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.SafeConstructor;
import org.yaml.snakeyaml.error.YAMLException;

/** Reads a paper's marking-scheme file; nothing about marks is decided here, it is all copied from the file. */
@Component
class PaperDefinitionReader {

    private static final int MAX_YAML_BYTES = 256 * 1024;
    private static final Pattern PAPER_ID = Pattern.compile("^[a-z]+-(\\d{4})-p(\\d+)$");
    private static final Set<String> SUBJECTS = Set.of("Physics", "Chemistry", "Mathematics");
    private static final Set<String> EXAMS = Set.of("JEE Main", "JEE Advanced");
    private static final List<String> OPTIONAL_KEYS = List.of("partial_rule", "numerical", "format");

    PaperDefinition read(Path file) throws IOException {
        if (Files.size(file) > MAX_YAML_BYTES) {
            throw new InvalidPaperFileException("file is larger than " + MAX_YAML_BYTES + " bytes");
        }
        Map<?, ?> document = load(Files.readAllBytes(file));
        String exam = text(document, "exam");
        if (!EXAMS.contains(exam)) {
            throw new InvalidPaperFileException("exam must be JEE Main or JEE Advanced");
        }
        Matcher id = PAPER_ID.matcher(text(document, "paper"));
        if (!id.matches()) {
            throw new InvalidPaperFileException("paper must look like adv-2024-p1");
        }
        int year = Integer.parseInt(id.group(1));
        if (!Integer.valueOf(year).equals(document.get("year"))) {
            throw new InvalidPaperFileException("year does not match the paper id");
        }
        return new PaperDefinition(id.group(0), exam, year, Integer.parseInt(id.group(2)), subjects(document),
                sections(document));
    }

    private Map<?, ?> load(byte[] content) throws IOException {
        LoaderOptions options = new LoaderOptions();
        options.setAllowDuplicateKeys(false);
        options.setMaxAliasesForCollections(10);
        try (Reader reader = new InputStreamReader(new ByteArrayInputStream(content), StandardCharsets.UTF_8)) {
            Object loaded = new Yaml(new SafeConstructor(options)).load(reader);
            if (loaded instanceof Map<?, ?> map) {
                return map;
            }
            throw new InvalidPaperFileException("file is not a YAML mapping");
        } catch (YAMLException malformed) {
            throw new InvalidPaperFileException("file is not valid YAML");
        }
    }

    private List<String> subjects(Map<?, ?> document) {
        if (!(document.get("subjects") instanceof List<?> listed) || listed.isEmpty()) {
            throw new InvalidPaperFileException("subjects must list the subjects in paper order");
        }
        List<String> subjects = new ArrayList<>();
        for (Object subject : listed) {
            if (!SUBJECTS.contains(subject) || subjects.contains(subject)) {
                throw new InvalidPaperFileException("subjects must be Physics, Chemistry and Mathematics, once each");
            }
            subjects.add((String) subject);
        }
        return subjects;
    }

    private List<PaperDefinition.SectionRule> sections(Map<?, ?> document) {
        if (!(document.get("sections") instanceof List<?> listed) || listed.isEmpty()) {
            throw new InvalidPaperFileException("sections are missing");
        }
        List<PaperDefinition.SectionRule> sections = new ArrayList<>();
        for (Object entry : listed) {
            if (!(entry instanceof Map<?, ?> section)) {
                throw new InvalidPaperFileException("each section must be a mapping");
            }
            sections.add(section(section, sections.size() + 1));
        }
        return sections;
    }

    private PaperDefinition.SectionRule section(Map<?, ?> section, int number) {
        if (!(section.get("questions") instanceof Integer questions) || questions < 1) {
            throw new InvalidPaperFileException("section " + number + " needs a question count of 1 or more");
        }
        Map<String, Object> scheme = new LinkedHashMap<>();
        scheme.put("correct", marks(section, "full", number));
        scheme.put("wrong", marks(section, "wrong", number));
        scheme.put("unattempted", marks(section, "unattempted", number));
        scheme.put("type", text(section, "type"));
        if (section.get("partial") instanceof List<?> partial && !partial.isEmpty()) {
            scheme.put("partial", partialRules(partial, number));
        }
        for (String key : OPTIONAL_KEYS) {
            if (section.get(key) != null) {
                scheme.put(key, section.get(key));
            }
        }
        return new PaperDefinition.SectionRule(number, questions, scheme);
    }

    // correct_options may be one number or a list; stored as a list so a reader of the scheme has one shape to handle.
    private List<Map<String, Object>> partialRules(List<?> partial, int number) {
        List<Map<String, Object>> rules = new ArrayList<>();
        for (Object entry : partial) {
            if (!(entry instanceof Map<?, ?> rule) || !(rule.get("chosen_correct") instanceof Integer chosen)
                    || !(rule.get("marks") instanceof Number ruleMarks) || rule.get("correct_options") == null) {
                throw new InvalidPaperFileException("section " + number + " has a partial rule that is not valid");
            }
            Object options = rule.get("correct_options");
            Map<String, Object> normalised = new LinkedHashMap<>();
            normalised.put("correct_options", options instanceof List<?> ? options : List.of(options));
            normalised.put("chosen_correct", chosen);
            normalised.put("marks", ruleMarks);
            rules.add(normalised);
        }
        return rules;
    }

    private Number marks(Map<?, ?> section, String field, int number) {
        if (section.get(field) instanceof Number value) {
            return value;
        }
        throw new InvalidPaperFileException("section " + number + " needs a number for " + field);
    }

    private String text(Map<?, ?> document, String field) {
        if (document.get(field) instanceof String value && !value.isBlank()) {
            return value.trim();
        }
        throw new InvalidPaperFileException(field + " is missing");
    }
}
