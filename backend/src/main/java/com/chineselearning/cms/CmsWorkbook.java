package com.chineselearning.cms;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public record CmsWorkbook(Map<String, List<Entry>> sheets) {
    public enum Sheet {
        METADATA("key", "value"),
        LESSONS("external_id", "lesson_no", "title"),
        VOCABULARY("external_id", "lesson_id", "hanzi", "pinyin", "meaning_vi"),
        GRAMMAR("external_id", "lesson_id", "pattern", "meaning_vi"),
        PASSAGES("external_id", "text"),
        LISTENING_SCRIPTS("external_id", "text"),
        QUESTIONS("external_id", "lesson_id", "skill", "type", "prompt", "explanation", "stimulus_id", "target"),
        QUESTION_OPTIONS("question_id", "role", "id", "text"),
        QUESTION_ANSWERS("question_id", "answer"),
        QUESTION_KNOWLEDGE("question_id", "knowledge_id");

        private final List<String> columns;
        Sheet(String... columns) { this.columns = List.of(columns); }
        public List<String> columns() { return columns; }
    }

    public record Entry(int row, Map<String, String> cells) {
        public String get(String key) { return cells == null || cells.get(key) == null ? "" : cells.get(key).strip(); }
    }

    public record Issue(String sheet, int row, String column, String message) {}

    static final int MAX_ROWS = 4000;
    static final int MAX_CELL_LENGTH = 12000;

    static final class Issues {
        private final List<Issue> list = new ArrayList<>();

        void add(Sheet sheet, int row, String column, String message) { add(sheet.name(), row, column, message); }

        void add(String sheet, int row, String column, String message) {
            var issue = new Issue(sheet, row, column, message);
            if (list.size() < 200 && !list.contains(issue)) list.add(issue);
        }

        List<Issue> all() { return List.copyOf(list); }
        boolean hasErrors() { return !list.isEmpty(); }
    }

    public List<Entry> rows(Sheet sheet) { return sheets.getOrDefault(sheet.name(), List.of()); }

    public static Map<String, List<String>> schema() {
        var schema = new LinkedHashMap<String, List<String>>();
        for (var sheet : Sheet.values()) schema.put(sheet.name(), sheet.columns());
        return schema;
    }

    static CmsWorkbook empty() {
        var sheets = new LinkedHashMap<String, List<Entry>>();
        for (var sheet : Sheet.values()) sheets.put(sheet.name(), List.of());
        sheets.put(Sheet.METADATA.name(), List.of(
            metadata(2, "hsk", "1"), metadata(3, "skills", "VOCABULARY"), metadata(4, "source", ""),
            metadata(5, "license", ""), metadata(6, "rights_confirmed", "false")
        ));
        return new CmsWorkbook(sheets);
    }

    private static Entry metadata(int row, String key, String value) {
        return new Entry(row, Map.of("key", key, "value", value));
    }
}
