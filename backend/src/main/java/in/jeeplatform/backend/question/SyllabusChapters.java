package in.jeeplatform.backend.question;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collection;
import java.util.List;
import java.util.Map;

import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.SafeConstructor;

/** The chapters and topics a question file may use, read from templates/syllabus-chapters.yaml. */
class SyllabusChapters {

    private final Map<String, Map<String, List<String>>> topicsBySubjectAndChapter;

    private SyllabusChapters(Map<String, Map<String, List<String>>> topicsBySubjectAndChapter) {
        this.topicsBySubjectAndChapter = topicsBySubjectAndChapter;
    }

    static SyllabusChapters load(Path questionBankRoot) throws IOException {
        Path file = questionBankRoot.resolve("templates").resolve("syllabus-chapters.yaml");
        try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            Object loaded = new Yaml(new SafeConstructor(new LoaderOptions())).load(reader);
            if (!(loaded instanceof Map<?, ?>)) {
                throw new IOException("syllabus-chapters.yaml is not a mapping of subjects");
            }
            @SuppressWarnings("unchecked")
            Map<String, Map<String, List<String>>> subjects = (Map<String, Map<String, List<String>>>) loaded;
            return new SyllabusChapters(subjects);
        }
    }

    Collection<String> subjects() {
        return topicsBySubjectAndChapter.keySet();
    }

    boolean hasChapter(String subject, String chapter) {
        Map<String, List<String>> chapters = topicsBySubjectAndChapter.get(subject);
        return chapters != null && chapters.containsKey(chapter);
    }

    boolean hasTopic(String subject, String chapter, String topic) {
        return hasChapter(subject, chapter) && topicsBySubjectAndChapter.get(subject).get(chapter).contains(topic);
    }
}
