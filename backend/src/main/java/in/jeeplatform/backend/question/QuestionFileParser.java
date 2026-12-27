package in.jeeplatform.backend.question;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import org.springframework.stereotype.Component;

/** Checks one question file's content against the question format and the chapter list. */
@Component
class QuestionFileParser {

    static final Set<String> IMPORTABLE_STATUSES = Set.of("approved", "published");

    private static final Set<String> STATUSES = Set.of("draft", "checked", "approved", "published", "rejected");
    private static final Set<String> TYPES = Set.of("single", "multiple", "numerical");
    private static final Set<String> DIFFICULTIES = Set.of("easy", "medium", "hard");

    /** Status is read on its own first, because files that are not approved yet may still be incomplete. */
    String readStatus(Map<String, Object> document) {
        String status = text(document, "status");
        if (!STATUSES.contains(status)) {
            throw new InvalidQuestionFileException("status must be one of " + new TreeSet<>(STATUSES));
        }
        return status;
    }

    ParsedQuestion parse(Map<String, Object> document, SyllabusChapters syllabus) {
        String subject = text(document, "subject");
        if (!syllabus.subjects().contains(subject)) {
            throw new InvalidQuestionFileException("subject " + subject + " is not Physics, Chemistry or Mathematics");
        }
        String chapter = text(document, "chapter");
        if (!syllabus.hasChapter(subject, chapter)) {
            throw new InvalidQuestionFileException("chapter " + chapter + " is not in the chapter list for " + subject);
        }
        String topic = text(document, "topic");
        if (!syllabus.hasTopic(subject, chapter, topic)) {
            throw new InvalidQuestionFileException("topic " + topic + " is not in the chapter list for " + chapter);
        }
        String type = oneOf(document, "type", TYPES);
        String difficulty = oneOf(document, "difficulty", DIFFICULTIES);
        Map<String, Object> source = map(document.get("source"), "source");
        List<Map<String, Object>> options = parseOptions(document.get("options"), type);
        Map<String, Object> answer = parseAnswer(document.get("answer"), type, options);
        return new ParsedQuestion(text(document, "id"), text(source, "exam"), whole(source, "year"),
                whole(source, "paper"), whole(source, "question_number"), subject, chapter, topic, difficulty, type,
                text(document, "stem"), options, answer, text(document, "solution"), readStatus(document),
                parseMedia(document.get("media")));
    }

    private List<Map<String, Object>> parseOptions(Object raw, String type) {
        if (type.equals("numerical")) {
            if (raw != null && !(raw instanceof List<?> list && list.isEmpty())) {
                throw new InvalidQuestionFileException("a numerical question must not have options");
            }
            return null;
        }
        if (!(raw instanceof List<?> items) || items.size() < 2) {
            throw new InvalidQuestionFileException("a " + type + " question needs at least two options");
        }
        List<Map<String, Object>> options = new ArrayList<>();
        Set<String> keys = new TreeSet<>();
        for (Object item : items) {
            Map<String, Object> option = map(item, "option");
            String key = text(option, "key");
            if (!keys.add(key)) {
                throw new InvalidQuestionFileException("option key " + key + " is used twice");
            }
            options.add(Map.of("key", key, "text", text(option, "text")));
        }
        return options;
    }

    private Map<String, Object> parseAnswer(Object raw, String type, List<Map<String, Object>> options) {
        Map<String, Object> answer = map(raw, "answer");
        Object accepted = answer.get("accepted");
        // A key that prints only a range, such as "[26 to 33]", has no single value to accept.
        boolean rangeOnly = type.equals("numerical") && answer.get("range") != null;
        if (!(accepted instanceof List<?> acceptedList) || (acceptedList.isEmpty() && !rangeOnly)
                || !matchesType(acceptedList, type, options)) {
            throw new InvalidQuestionFileException("answer does not match type " + type);
        }
        if (type.equals("numerical")) {
            checkRange(answer.get("range"));
            if (Boolean.TRUE.equals(answer.get("integer")) && acceptedList.stream().anyMatch(this::hasFraction)) {
                throw new InvalidQuestionFileException("answer does not match type numerical");
            }
        }
        Map<String, Object> stored = new LinkedHashMap<>();
        stored.put("accepted", acceptedList);
        stored.put("range", answer.get("range"));
        stored.put("integer", Boolean.TRUE.equals(answer.get("integer")));
        stored.put("keyText", answer.get("key_text"));
        stored.put("status", answer.get("status"));
        return stored;
    }

    private boolean matchesType(List<?> accepted, String type, List<Map<String, Object>> options) {
        if (type.equals("numerical")) {
            return accepted.stream().allMatch(value -> value instanceof Number);
        }
        Set<String> optionKeys = options.stream().map(option -> option.get("key").toString())
                .collect(java.util.stream.Collectors.toSet());
        for (Object combination : accepted) {
            if (!(combination instanceof List<?> keys) || keys.isEmpty()
                    || (type.equals("single") && keys.size() != 1)
                    || !keys.stream().allMatch(key -> key != null && optionKeys.contains(key.toString()))) {
                return false;
            }
        }
        return true;
    }

    private void checkRange(Object range) {
        if (range == null) {
            return;
        }
        Map<String, Object> bounds = map(range, "answer range");
        if (!(bounds.get("min") instanceof Number min) || !(bounds.get("max") instanceof Number max)
                || min.doubleValue() > max.doubleValue()) {
            throw new InvalidQuestionFileException("answer does not match type numerical");
        }
    }

    private boolean hasFraction(Object value) {
        double number = ((Number) value).doubleValue();
        return number != Math.rint(number);
    }

    private List<ParsedQuestion.MediaReference> parseMedia(Object raw) {
        if (raw == null) {
            return List.of();
        }
        if (!(raw instanceof List<?> items)) {
            throw new InvalidQuestionFileException("media must be a list");
        }
        List<ParsedQuestion.MediaReference> media = new ArrayList<>();
        for (Object item : items) {
            Map<String, Object> entry = map(item, "media entry");
            media.add(new ParsedQuestion.MediaReference(text(entry, "file"), text(entry, "alt")));
        }
        return media;
    }

    private String oneOf(Map<String, Object> document, String field, Set<String> allowed) {
        String value = text(document, field);
        if (!allowed.contains(value)) {
            throw new InvalidQuestionFileException(field + " must be one of " + new TreeSet<>(allowed));
        }
        return value;
    }

    private String text(Map<String, Object> document, String field) {
        Object value = document.get(field);
        if (value == null || value.toString().isBlank()) {
            throw new InvalidQuestionFileException(field + " is missing");
        }
        return value.toString().strip();
    }

    private Integer whole(Map<String, Object> document, String field) {
        Object value = document.get(field);
        if (value == null) {
            return null;
        }
        if (!(value instanceof Integer number)) {
            throw new InvalidQuestionFileException(field + " must be a whole number");
        }
        return number;
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> map(Object value, String name) {
        if (!(value instanceof Map<?, ?>)) {
            throw new InvalidQuestionFileException(name + " is missing or not a mapping");
        }
        return (Map<String, Object>) value;
    }
}
