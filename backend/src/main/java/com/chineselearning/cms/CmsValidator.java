package com.chineselearning.cms;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;

import com.chineselearning.cms.CmsWorkbook.Entry;
import com.chineselearning.cms.CmsWorkbook.Issues;
import com.chineselearning.cms.CmsWorkbook.Sheet;
import com.chineselearning.dto.response.QuestionResponse;
import com.chineselearning.dto.response.QuestionResponse.Option;
import com.chineselearning.entity.QuestionType;
import com.chineselearning.grading.AdvancedGrading;
import com.chineselearning.grading.AnswerInput;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ObjectNode;

@Component
class CmsValidator {
    static final List<String> SKILLS = List.of("VOCABULARY", "LISTENING", "WRITING", "GRAMMAR", "READING");
    private static final Set<String> METADATA = Set.of("hsk", "skills", "source", "license", "rights_confirmed");
    private static final Pattern ID = Pattern.compile("[A-Za-z0-9][A-Za-z0-9_.-]{0,79}");
    private static final UUID VALIDATION_ID = new UUID(0, 0);
    private final ObjectMapper json;

    record Metadata(int hsk, Set<String> skills, String source, String license, boolean rightsConfirmed) {}
    record Question(Entry row, QuestionType type, ObjectNode prompt, JsonNode answer, List<String> knowledgeIds) {
        String id() { return row.get("external_id"); }
        String skill() { return row.get("skill"); }
    }
    record Validated(Metadata metadata, Map<String, Question> questions) {}

    CmsValidator(ObjectMapper json) {
        this.json = json.rebuild().enable(tools.jackson.databind.DeserializationFeature.FAIL_ON_READING_DUP_TREE_KEY,
            tools.jackson.databind.DeserializationFeature.FAIL_ON_TRAILING_TOKENS).build();
    }

    void structure(CmsWorkbook book, Issues issues) {
        if (book == null || book.sheets() == null) {
            issues.add("WORKBOOK", 0, "sheets", "Thiếu bảng dữ liệu.");
            return;
        }
        for (String name : book.sheets().keySet()) {
            if (!CmsWorkbook.schema().containsKey(name)) issues.add(name, 1, "sheet", "Sheet không nằm trong schema.");
        }
        int rowCount = 0;
        long textLength = 0;
        for (var sheet : Sheet.values()) {
            var entries = book.sheets().get(sheet.name());
            if (entries == null) {
                issues.add(sheet, 1, "sheet", "Thiếu sheet bắt buộc.");
                continue;
            }
            var rows = new HashSet<Integer>();
            for (var entry : entries) {
                if (++rowCount > CmsWorkbook.MAX_ROWS) {
                    issues.add(sheet, 0, "row", "Workbook vượt giới hạn 4.000 dòng.");
                    return;
                }
                if (entry == null || entry.cells() == null || entry.row() < 2 || entry.row() > CmsWorkbook.MAX_ROWS + 1
                    || !rows.add(entry.row())) {
                    issues.add(sheet, entry == null ? 0 : entry.row(), "row", "Dòng dữ liệu không hợp lệ hoặc bị lặp.");
                    continue;
                }
                for (var cell : entry.cells().entrySet()) {
                    String value = cell.getValue();
                    if (!sheet.columns().contains(cell.getKey()) || value == null || value.length() > CmsWorkbook.MAX_CELL_LENGTH
                            || value.indexOf(0) >= 0) {
                        issues.add(sheet, entry.row(), cell.getKey(), "Cột không hợp lệ hoặc dữ liệu vượt giới hạn ô.");
                    }
                    textLength += value == null ? 0 : value.length();
                    if (textLength > 1_500_000) {
                        issues.add(sheet, entry.row(), cell.getKey(), "Workbook vượt giới hạn tổng dung lượng văn bản.");
                        return;
                    }
                }
            }
        }
    }

    Validated validate(CmsWorkbook book, Issues issues) {
        structure(book, issues);
        if (issues.hasErrors()) return null;
        var metadata = metadata(book, issues);
        var lessons = index(book, Sheet.LESSONS, "external_id", issues);
        var lessonNumbers = new HashSet<Integer>();
        for (var row : lessons.values()) {
            int number = number(row, "lesson_no", 1, 9999, Sheet.LESSONS, issues);
            if (number > 0 && !lessonNumbers.add(number)) error(issues, Sheet.LESSONS, row, "lesson_no", "Số bài học bị trùng.");
            required(row, "title", 240, Sheet.LESSONS, issues);
        }

        var knowledge = new LinkedHashMap<String, Entry>();
        for (var sheet : List.of(Sheet.VOCABULARY, Sheet.GRAMMAR)) {
            for (var entry : index(book, sheet, "external_id", issues).entrySet()) {
                var row = entry.getValue();
                if (knowledge.putIfAbsent(entry.getKey(), row) != null) {
                    error(issues, sheet, row, "external_id", "Mã mục kiến thức bị trùng giữa các sheet.");
                }
                reference(lessons, row, "lesson_id", sheet, issues);
                required(row, "meaning_vi", 2000, sheet, issues);
                if (sheet == Sheet.VOCABULARY) {
                    required(row, "hanzi", 200, sheet, issues);
                    required(row, "pinyin", 300, sheet, issues);
                } else {
                    required(row, "pattern", 1000, sheet, issues);
                }
            }
        }

        var passages = index(book, Sheet.PASSAGES, "external_id", issues);
        var scripts = index(book, Sheet.LISTENING_SCRIPTS, "external_id", issues);
        passages.values().forEach(row -> required(row, "text", 6000, Sheet.PASSAGES, issues));
        scripts.forEach((id, row) -> {
            required(row, "text", 400, Sheet.LISTENING_SCRIPTS, issues);
            if (passages.containsKey(id)) error(issues, Sheet.LISTENING_SCRIPTS, row, "external_id", "Mã đoạn đã dùng cho bài đọc.");
        });

        var questions = index(book, Sheet.QUESTIONS, "external_id", issues);
        var answers = uniqueAnswers(book, questions, issues);
        var options = groupRelated(book, Sheet.QUESTION_OPTIONS, questions, issues);
        var links = groupRelated(book, Sheet.QUESTION_KNOWLEDGE, questions, issues);
        if (questions.isEmpty()) issues.add(Sheet.QUESTIONS, 2, "external_id", "Cần ít nhất một câu hỏi.");
        var result = new LinkedHashMap<String, Question>();
        for (var question : questions.values()) {
            String id = question.get("external_id");
            reference(lessons, question, "lesson_id", Sheet.QUESTIONS, issues);
            required(question, "prompt", 4000, Sheet.QUESTIONS, issues);
            required(question, "explanation", 4000, Sheet.QUESTIONS, issues);
            String skill = question.get("skill");
            if (!metadata.skills().contains(skill)) error(issues, Sheet.QUESTIONS, question, "skill", "Nhóm nằm ngoài phạm vi METADATA.");
            validateStimulus(question, skill, passages, scripts, issues);
            var knowledgeIds = linkedKnowledge(question, links.getOrDefault(id, List.of()), knowledge, issues);
            var type = questionType(question, issues);
            if (type == null) continue;

            var prompt = json.createObjectNode().put("text", question.get("prompt"));
            if ("HANDWRITING".equals(type.name())) {
                var target = question.get("target");
                if (!target.matches("\\p{IsHan}")) error(issues, Sheet.QUESTIONS, question, "target", "Cần đúng một chữ Hán mẫu.");
                prompt.put("target", target);
            } else if (!question.get("target").isEmpty()) {
                error(issues, Sheet.QUESTIONS, question, "target", "Chỉ dùng cho HANDWRITING.");
            }
            var choices = choices(type, options.getOrDefault(id, List.of()), question, issues);
            choices.forEach((role, values) -> prompt.set(role, json.valueToTree(values)));
            var answer = validateAnswer(question, type, choices, answers.get(id), issues);
            result.put(id, new Question(question, type, prompt, answer, knowledgeIds));
        }
        return issues.hasErrors() ? null : new Validated(metadata, result);
    }

    private Metadata metadata(CmsWorkbook book, Issues issues) {
        var entries = new LinkedHashMap<String, Entry>();
        for (var row : book.rows(Sheet.METADATA)) {
            String key = row.get("key");
            if (!METADATA.contains(key) || entries.putIfAbsent(key, row) != null) {
                error(issues, Sheet.METADATA, row, "key", "Khóa METADATA không hợp lệ hoặc bị lặp.");
            }
        }
        for (String key : METADATA.stream().sorted().toList()) {
            if (!entries.containsKey(key)) issues.add(Sheet.METADATA, 1, "key", "Thiếu khóa " + key + ".");
        }
        int hsk = number(meta(entries, "hsk"), "value", 1, 3, Sheet.METADATA, issues);
        var skills = new LinkedHashSet<String>();
        var skillRow = meta(entries, "skills");
        for (String skill : skillRow.get("value").split(",", -1)) {
            if (!SKILLS.contains(skill.strip()) || !skills.add(skill.strip())) {
                error(issues, Sheet.METADATA, skillRow, "value", "Danh sách nhóm không hợp lệ hoặc bị lặp.");
            }
        }
        var source = meta(entries, "source");
        var license = meta(entries, "license");
        var rights = meta(entries, "rights_confirmed");
        required(source, "value", 1000, Sheet.METADATA, issues);
        required(license, "value", 1000, Sheet.METADATA, issues);
        if (!Set.of("true", "false").contains(rights.get("value").toLowerCase(java.util.Locale.ROOT))) {
            error(issues, Sheet.METADATA, rights, "value", "Dùng true hoặc false cho xác nhận quyền nội dung.");
        }
        return new Metadata(hsk, skills, source.get("value"), license.get("value"), Boolean.parseBoolean(rights.get("value")));
    }

    private static Entry meta(Map<String, Entry> entries, String key) {
        return entries.getOrDefault(key, new Entry(1, Map.of()));
    }

    private static Map<String, Entry> index(CmsWorkbook book, Sheet sheet, String column, Issues issues) {
        var rows = new LinkedHashMap<String, Entry>();
        for (var row : book.rows(sheet)) {
            String id = row.get(column);
            if (!ID.matcher(id).matches()) error(issues, sheet, row, column, "Mã bắt buộc, tối đa 80 ký tự chữ, số, dấu chấm, gạch nối hoặc gạch dưới.");
            else if (rows.putIfAbsent(id, row) != null) error(issues, sheet, row, column, "Mã bị lặp.");
        }
        return rows;
    }

    private static Map<String, List<Entry>> groupRelated(CmsWorkbook book, Sheet sheet, Map<String, Entry> questions, Issues issues) {
        var groups = new LinkedHashMap<String, List<Entry>>();
        for (var row : book.rows(sheet)) {
            if (reference(questions, row, "question_id", sheet, issues)) {
                groups.computeIfAbsent(row.get("question_id"), key -> new ArrayList<>()).add(row);
            }
        }
        return groups;
    }

    private static Map<String, Entry> uniqueAnswers(CmsWorkbook book, Map<String, Entry> questions, Issues issues) {
        var answers = new LinkedHashMap<String, Entry>();
        groupRelated(book, Sheet.QUESTION_ANSWERS, questions, issues).forEach((id, rows) -> {
            answers.put(id, rows.getFirst());
            for (var duplicate : rows.subList(1, rows.size())) {
                error(issues, Sheet.QUESTION_ANSWERS, duplicate, "question_id", "Mỗi câu chỉ có một khóa đáp án.");
            }
        });
        return answers;
    }

    private static void validateStimulus(Entry row, String skill, Map<String, Entry> passages,
                                         Map<String, Entry> scripts, Issues issues) {
        switch (skill) {
            case "READING" -> reference(passages, row, "stimulus_id", Sheet.QUESTIONS, issues);
            case "LISTENING" -> reference(scripts, row, "stimulus_id", Sheet.QUESTIONS, issues);
            default -> {
                if (!row.get("stimulus_id").isEmpty()) error(issues, Sheet.QUESTIONS, row, "stimulus_id", "Chỉ gắn đoạn cho câu Nghe hoặc Đọc.");
            }
        }
    }

    private static List<String> linkedKnowledge(Entry question, List<Entry> rows, Map<String, Entry> knowledge, Issues issues) {
        var linked = new LinkedHashSet<String>();
        for (var row : rows) {
            String id = row.get("knowledge_id");
            if (!reference(knowledge, row, "knowledge_id", Sheet.QUESTION_KNOWLEDGE, issues)) continue;
            if (!knowledge.get(id).get("lesson_id").equals(question.get("lesson_id"))) {
                error(issues, Sheet.QUESTION_KNOWLEDGE, row, "knowledge_id", "Mục kiến thức phải thuộc bài học của câu hỏi.");
            }
            if (!linked.add(id)) error(issues, Sheet.QUESTION_KNOWLEDGE, row, "knowledge_id", "Liên kết bị lặp.");
        }
        return List.copyOf(linked);
    }

    private static QuestionType questionType(Entry question, Issues issues) {
        try {
            return QuestionType.valueOf(question.get("type"));
        } catch (IllegalArgumentException invalid) {
            error(issues, Sheet.QUESTIONS, question, "type", "Loại câu hỏi không hợp lệ.");
            return null;
        }
    }

    private static Map<String, List<Option>> choices(QuestionType type, List<Entry> entries, Entry question, Issues issues) {
        Map<String, Integer> expected = switch (type) {
            case SINGLE_CHOICE, MULTIPLE_CHOICE -> Map.of("options", 2);
            case WORD_ORDER -> Map.of("tokens", 2);
            case MATCHING -> Map.of("left", 1, "right", 1);
            case FILL_IN_BLANK -> Map.of("blanks", 1);
            default -> Map.of();
        };
        var groups = new LinkedHashMap<String, List<Option>>();
        var keys = new HashSet<String>();
        for (var row : entries) {
            String role = row.get("role");
            String id = row.get("id");
            if (!expected.containsKey(role)) {
                error(issues, Sheet.QUESTION_OPTIONS, row, "role", "Vai trò không phù hợp với loại câu.");
                continue;
            }
            if (!ID.matcher(id).matches() || !keys.add(role + ":" + id)) {
                error(issues, Sheet.QUESTION_OPTIONS, row, "id", "Mã lựa chọn không hợp lệ hoặc bị lặp.");
                continue;
            }
            required(row, "text", 1000, Sheet.QUESTION_OPTIONS, issues);
            groups.computeIfAbsent(role, key -> new ArrayList<>()).add(new Option(id, row.get("text")));
        }
        expected.forEach((role, minimum) -> {
            int size = groups.getOrDefault(role, List.of()).size();
            if (size < minimum || size > 64) error(issues, Sheet.QUESTIONS, question, "type", "Số mục " + role + " không hợp lệ.");
        });
        return groups;
    }

    private JsonNode validateAnswer(Entry question, QuestionType type, Map<String, List<Option>> options, Entry row, Issues issues) {
        if (row == null) {
            error(issues, Sheet.QUESTIONS, question, "external_id", "Câu hỏi chưa có dòng QUESTION_ANSWERS.");
            return null;
        }
        try {
            var answer = json.readTree(row.get("answer"));
            var content = new QuestionResponse(VALIDATION_ID, VALIDATION_ID, 1, type, question.get("skill"),
                question.get("prompt"), options.getOrDefault("options", List.of()), options.getOrDefault("tokens", List.of()),
                options.getOrDefault("blanks", List.of()), options.getOrDefault("left", List.of()),
                options.getOrDefault("right", List.of()), question.get("target"), null, null);
            var value = answer.path(type.answerField());
            boolean complete = switch (type) {
                case FILL_IN_BLANK -> value.size() == content.blanks().size()
                    && value.properties().stream().allMatch(entry -> !AdvancedGrading.empty(entry.getValue()));
                case MATCHING -> value.size() == content.left().size()
                    && value.properties().stream().map(entry -> entry.getValue().asString()).distinct().count() == value.size();
                case WORD_ORDER -> value.size() == content.tokens().size();
                default -> true;
            };
            if (complete && !AdvancedGrading.empty(value) && AnswerInput.valid(answer, content, false)) {
                if (AdvancedGrading.TYPES.contains(type)) AdvancedGrading.grade(type, answer, answer, BigDecimal.ONE);
                return answer;
            }
        } catch (RuntimeException invalid) {
            // Return only a location and a fixed validation message.
        }
        error(issues, Sheet.QUESTION_ANSWERS, row, "answer", "JSON đáp án không đúng kiểu hoặc không khớp các lựa chọn của câu.");
        return null;
    }

    private static boolean reference(Map<String, Entry> index, Entry row, String column, Sheet sheet, Issues issues) {
        if (index.containsKey(row.get(column))) return true;
        error(issues, sheet, row, column, "Không tìm thấy mã tham chiếu trong workbook.");
        return false;
    }

    private static int number(Entry row, String column, int min, int max, Sheet sheet, Issues issues) {
        try {
            int value = Integer.parseInt(row.get(column));
            if (value >= min && value <= max) return value;
        } catch (NumberFormatException ignored) {}
        error(issues, sheet, row, column, "Cần số nguyên từ " + min + " đến " + max + ".");
        return 0;
    }

    private static void required(Entry row, String column, int max, Sheet sheet, Issues issues) {
        if (row.get(column).isBlank() || row.get(column).length() > max) {
            error(issues, sheet, row, column, "Giá trị bắt buộc, tối đa " + max + " ký tự.");
        }
    }

    private static void error(Issues issues, Sheet sheet, Entry row, String column, String message) {
        issues.add(sheet, row.row(), column, message);
    }
}
