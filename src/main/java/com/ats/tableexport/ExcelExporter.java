package com.ats.tableexport;

import org.apache.poi.ss.usermodel.BorderStyle;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.HorizontalAlignment;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.VerticalAlignment;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.ss.util.WorkbookUtil;
import org.apache.poi.xssf.usermodel.XSSFCellStyle;
import org.apache.poi.xssf.usermodel.XSSFColor;
import org.apache.poi.xssf.usermodel.XSSFFont;
import org.apache.poi.xssf.usermodel.XSSFSheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Date;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Writes tables to an .xlsx workbook: one sheet per table. */
final class ExcelExporter {

    /** Excel's own limit for text in one cell. */
    private static final int MAX_CELL_TEXT = 32_767;
    private static final int MIN_WIDTH_CHARS = 8;
    private static final int MAX_WIDTH_CHARS = 60;

    private ExcelExporter() {
    }

    static byte[] export(List<TableData> tables) {
        try (XSSFWorkbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Styles styles = new Styles(wb);
            Set<String> usedNames = new HashSet<>();
            for (TableData table : tables) {
                writeSheet(wb, styles, table, uniqueSheetName(table.getTitle(), usedNames));
            }
            wb.write(out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new TableExportException("Could not create the Excel file", e);
        }
    }

    private static void writeSheet(XSSFWorkbook wb, Styles styles, TableData table, String sheetName) {
        XSSFSheet sheet = wb.createSheet(sheetName);
        sheet.setRightToLeft(table.isRightToLeft());
        List<Column> columns = table.getColumns();
        int lastCol = columns.size() - 1;
        int r = 0;

        // Title (and subtitle) above the table
        Row titleRow = sheet.createRow(r);
        titleRow.setHeightInPoints(22);
        Cell titleCell = titleRow.createCell(0);
        titleCell.setCellValue(table.getTitle());
        titleCell.setCellStyle(styles.title);
        if (lastCol > 0) {
            sheet.addMergedRegion(new CellRangeAddress(r, r, 0, lastCol));
        }
        r++;
        if (table.getSubtitle() != null) {
            Cell sub = sheet.createRow(r).createCell(0);
            sub.setCellValue(table.getSubtitle());
            sub.setCellStyle(styles.subtitle);
            if (lastCol > 0) {
                sheet.addMergedRegion(new CellRangeAddress(r, r, 0, lastCol));
            }
            r++;
        }
        r++; // empty row

        // Header
        int headerRowIndex = r;
        Row header = sheet.createRow(r++);
        int[] widths = new int[columns.size()];
        for (int c = 0; c < columns.size(); c++) {
            Cell cell = header.createCell(c);
            cell.setCellValue(columns.get(c).header());
            cell.setCellStyle(styles.header);
            widths[c] = columns.get(c).header().length() + 4; // room for the filter arrow
        }

        // Data
        for (List<Object> values : table.getRows()) {
            Row row = sheet.createRow(r++);
            for (int c = 0; c < columns.size(); c++) {
                Object value = values.get(c);
                Cell cell = row.createCell(c);
                writeValue(cell, value, columns.get(c).align(), styles);
                widths[c] = Math.max(widths[c], longestLine(Values.text(value)) + 2);
            }
        }

        // Usability: header stays visible, filter arrows, sensible widths
        sheet.createFreezePane(0, headerRowIndex + 1);
        sheet.setAutoFilter(new CellRangeAddress(headerRowIndex, Math.max(headerRowIndex, r - 1), 0, lastCol));
        for (int c = 0; c < widths.length; c++) {
            int chars = Math.max(MIN_WIDTH_CHARS, Math.min(MAX_WIDTH_CHARS, widths[c]));
            sheet.setColumnWidth(c, chars * 256);
        }
    }

    private static void writeValue(Cell cell, Object value, Align align, Styles styles) {
        if (value == null) {
            cell.setBlank();
            cell.setCellStyle(styles.text(align));
        } else if (value instanceof Number n) {
            cell.setCellValue(n.doubleValue());
            cell.setCellStyle(styles.number(align, isWhole(n)));
        } else if (value instanceof Boolean b) {
            cell.setCellValue(b ? "Yes" : "No");
            cell.setCellStyle(styles.text(align));
        } else if (value instanceof LocalDateTime dt) {
            cell.setCellValue(dt);
            cell.setCellStyle(styles.dateTime(align));
        } else if (value instanceof LocalDate d) {
            cell.setCellValue(d);
            cell.setCellStyle(styles.date(align));
        } else if (value instanceof Date d) {
            cell.setCellValue(d);
            cell.setCellStyle(styles.dateTime(align));
        } else {
            String text = Values.text(value);
            if (text.length() > MAX_CELL_TEXT) {
                text = text.substring(0, MAX_CELL_TEXT - 1) + "…";
            }
            cell.setCellValue(text);
            cell.setCellStyle(text.indexOf('\n') >= 0 ? styles.wrapped(align) : styles.text(align));
        }
    }

    private static boolean isWhole(Number n) {
        return n instanceof Integer || n instanceof Long || n instanceof Short || n instanceof Byte
                || n instanceof java.math.BigInteger;
    }

    private static int longestLine(String text) {
        int longest = 0;
        for (String line : text.split("\n", -1)) {
            longest = Math.max(longest, line.length());
        }
        return longest;
    }

    /** Excel sheet names: max 31 chars, no []:*?/\ characters, unique (case-insensitive). */
    static String uniqueSheetName(String title, Set<String> used) {
        String base = WorkbookUtil.createSafeSheetName(title);
        String name = base;
        int n = 2;
        while (used.contains(name.toLowerCase(Locale.ROOT))) {
            String suffix = " (" + n++ + ")";
            name = (base.length() + suffix.length() > 31 ? base.substring(0, 31 - suffix.length()) : base) + suffix;
        }
        used.add(name.toLowerCase(Locale.ROOT));
        return name;
    }

    /** Cell styles are shared: Excel limits how many a workbook may contain. */
    private static final class Styles {
        final XSSFCellStyle title;
        final XSSFCellStyle subtitle;
        final XSSFCellStyle header;
        private final XSSFWorkbook wb;
        private final short dateTimeFormat;
        private final short dateFormat;
        private final short integerFormat;
        private final short decimalFormat;
        private final Map<Align, XSSFCellStyle> textStyles = new EnumMap<>(Align.class);
        private final Map<Align, XSSFCellStyle> wrappedStyles = new EnumMap<>(Align.class);
        private final Map<Align, XSSFCellStyle> integerStyles = new EnumMap<>(Align.class);
        private final Map<Align, XSSFCellStyle> decimalStyles = new EnumMap<>(Align.class);
        private final Map<Align, XSSFCellStyle> dateTimeStyles = new EnumMap<>(Align.class);
        private final Map<Align, XSSFCellStyle> dateStyles = new EnumMap<>(Align.class);

        Styles(XSSFWorkbook wb) {
            this.wb = wb;
            var formats = wb.getCreationHelper().createDataFormat();
            dateTimeFormat = formats.getFormat("yyyy-mm-dd hh:mm");
            dateFormat = formats.getFormat("yyyy-mm-dd");
            integerFormat = formats.getFormat("0");
            decimalFormat = formats.getFormat("#,##0.00");

            XSSFFont titleFont = wb.createFont();
            titleFont.setBold(true);
            titleFont.setFontHeightInPoints((short) 14);
            title = wb.createCellStyle();
            title.setFont(titleFont);

            XSSFFont subFont = wb.createFont();
            subFont.setItalic(true);
            subFont.setColor(IndexedColors.GREY_50_PERCENT.getIndex());
            subtitle = wb.createCellStyle();
            subtitle.setFont(subFont);

            XSSFFont headerFont = wb.createFont();
            headerFont.setBold(true);
            headerFont.setColor(IndexedColors.WHITE.getIndex());
            header = wb.createCellStyle();
            header.setFont(headerFont);
            header.setFillForegroundColor(new XSSFColor(new byte[]{0x16, 0x21, 0x3a}, null));
            header.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            header.setVerticalAlignment(VerticalAlignment.CENTER);
            borders(header);
        }

        XSSFCellStyle text(Align a) {
            return textStyles.computeIfAbsent(a, k -> base(k, (short) -1, false));
        }

        XSSFCellStyle wrapped(Align a) {
            return wrappedStyles.computeIfAbsent(a, k -> base(k, (short) -1, true));
        }

        XSSFCellStyle number(Align a, boolean whole) {
            return whole
                    ? integerStyles.computeIfAbsent(a, k -> base(k, integerFormat, false))
                    : decimalStyles.computeIfAbsent(a, k -> base(k, decimalFormat, false));
        }

        XSSFCellStyle dateTime(Align a) {
            return dateTimeStyles.computeIfAbsent(a, k -> base(k, dateTimeFormat, false));
        }

        XSSFCellStyle date(Align a) {
            return dateStyles.computeIfAbsent(a, k -> base(k, dateFormat, false));
        }

        private XSSFCellStyle base(Align align, short format, boolean wrap) {
            XSSFCellStyle s = wb.createCellStyle();
            s.setAlignment(switch (align) {
                case LEFT -> HorizontalAlignment.LEFT;
                case CENTER -> HorizontalAlignment.CENTER;
                case RIGHT -> HorizontalAlignment.RIGHT;
            });
            s.setVerticalAlignment(VerticalAlignment.TOP);
            if (format >= 0) {
                s.setDataFormat(format);
            }
            s.setWrapText(wrap);
            borders(s);
            return s;
        }

        private static void borders(XSSFCellStyle s) {
            s.setBorderTop(BorderStyle.THIN);
            s.setBorderBottom(BorderStyle.THIN);
            s.setBorderLeft(BorderStyle.THIN);
            s.setBorderRight(BorderStyle.THIN);
            s.setTopBorderColor(IndexedColors.GREY_25_PERCENT.getIndex());
            s.setBottomBorderColor(IndexedColors.GREY_25_PERCENT.getIndex());
            s.setLeftBorderColor(IndexedColors.GREY_25_PERCENT.getIndex());
            s.setRightBorderColor(IndexedColors.GREY_25_PERCENT.getIndex());
        }
    }
}
