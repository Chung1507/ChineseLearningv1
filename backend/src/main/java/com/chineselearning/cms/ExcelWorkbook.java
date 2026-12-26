package com.chineselearning.cms;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Locale;

import com.chineselearning.cms.CmsWorkbook.Entry;
import com.chineselearning.cms.CmsWorkbook.Issues;
import com.chineselearning.cms.CmsWorkbook.Sheet;
import org.apache.poi.openxml4j.util.ZipSecureFile;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.util.CellReference;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Component;

@Component
class ExcelWorkbook {
    static final int MAX_BYTES = 2 * 1024 * 1024;

    static {
        ZipSecureFile.setMaxEntrySize(4L * 1024 * 1024);
        ZipSecureFile.setMaxTextSize(4L * 1024 * 1024);
        ZipSecureFile.setMaxFileCount(80);
    }

    CmsWorkbook parse(String name, byte[] bytes, Issues issues) {
        if (name == null || !name.toLowerCase(Locale.ROOT).endsWith(".xlsx")
            || bytes.length == 0 || bytes.length > MAX_BYTES) {
            issues.add("WORKBOOK", 0, "file", "Chỉ nhận .xlsx dung lượng tối đa 2 MiB.");
            return null;
        }
        try (var book = new XSSFWorkbook(new ByteArrayInputStream(bytes))) {
            boolean executableContent = book.isMacroEnabled() || !book.getExternalLinksTable().isEmpty();
            for (var part : book.getPackage().getParts()) {
                String path = part.getPartName().getName().toLowerCase(Locale.ROOT);
                if (path.contains("vbaproject") || path.contains("/embeddings/") || path.contains("/macrosheets/")) {
                    executableContent = true;
                }
            }
            if (executableContent) {
                issues.add("WORKBOOK", 0, "file", "Workbook có macro, đối tượng nhúng hoặc liên kết ngoài.");
                return null;
            }
            return read(book, issues);
        } catch (IOException | org.apache.poi.openxml4j.exceptions.InvalidFormatException | RuntimeException failure) {
            issues.add("WORKBOOK", 0, "file", "Không đọc được tệp .xlsx hợp lệ.");
            return null;
        }
    }

    private CmsWorkbook read(XSSFWorkbook book, Issues issues) {
        var expected = CmsWorkbook.schema();
        for (var sheet : book) {
            if (!expected.containsKey(sheet.getSheetName())) {
                issues.add(sheet.getSheetName(), 1, "sheet", "Sheet không nằm trong schema.");
            }
        }
        var rowsBySheet = new LinkedHashMap<String, java.util.List<Entry>>();
        var formatter = new DataFormatter(Locale.ROOT);
        int count = 0;
        for (var sheet : Sheet.values()) {
            var tab = book.getSheet(sheet.name());
            if (tab == null) {
                issues.add(sheet, 1, "sheet", "Thiếu sheet bắt buộc.");
                continue;
            }
            var header = tab.getRow(0);
            for (int index = 0; index < sheet.columns().size(); index++) {
                var cell = header == null ? null : header.getCell(index);
                String column = sheet.columns().get(index);
                if (!column.equals(readCell(cell, formatter, issues, sheet, 1, column))) {
                    issues.add(sheet, 1, CellReference.convertNumToColString(index), "Cần tiêu đề " + column + ".");
                }
            }
            var entries = new ArrayList<Entry>();
            for (var row : tab) {
                int number = row.getRowNum() + 1;
                if (number > CmsWorkbook.MAX_ROWS + 1 || ++count > CmsWorkbook.MAX_ROWS + Sheet.values().length) {
                    issues.add(sheet, number, "row", "Workbook vượt giới hạn 4.000 dòng.");
                    return null;
                }
                var values = new LinkedHashMap<String, String>();
                for (var cell : row) {
                    int index = cell.getColumnIndex();
                    String column = index < sheet.columns().size() ? sheet.columns().get(index)
                        : CellReference.convertNumToColString(index);
                    String value = readCell(cell, formatter, issues, sheet, number, column);
                    if (index >= sheet.columns().size() && !value.isBlank()) {
                        issues.add(sheet, number, column, "Cột không nằm trong schema.");
                    } else if (number > 1 && !value.isBlank()) {
                        values.put(column, value);
                    }
                }
                if (!values.isEmpty()) entries.add(new Entry(number, values));
            }
            rowsBySheet.put(sheet.name(), entries);
        }
        return new CmsWorkbook(rowsBySheet);
    }

    private String readCell(Cell cell, DataFormatter formatter, Issues issues, Sheet sheet, int row, String column) {
        if (cell == null) return "";
        return switch (cell.getCellType()) {
            case FORMULA, ERROR -> {
                issues.add(sheet, row, column, "Ô công thức hoặc ô lỗi không được chấp nhận.");
                yield "";
            }
            default -> formatter.formatCellValue(cell).strip();
        };
    }

    byte[] template() throws IOException {
        try (var workbook = new XSSFWorkbook(); var bytes = new ByteArrayOutputStream()) {
            var initial = CmsWorkbook.empty();
            for (var sheet : Sheet.values()) {
                var tab = workbook.createSheet(sheet.name());
                var header = tab.createRow(0);
                for (int i = 0; i < sheet.columns().size(); i++) {
                    header.createCell(i).setCellValue(sheet.columns().get(i));
                    tab.setColumnWidth(i, Math.min(42, Math.max(16, sheet.columns().get(i).length() + 3)) * 256);
                }
                tab.createFreezePane(0, 1);
                for (var entry : initial.rows(sheet)) {
                    var row = tab.createRow(entry.row() - 1);
                    for (int i = 0; i < sheet.columns().size(); i++) row.createCell(i).setCellValue(entry.get(sheet.columns().get(i)));
                }
            }
            workbook.write(bytes);
            return bytes.toByteArray();
        }
    }
}
