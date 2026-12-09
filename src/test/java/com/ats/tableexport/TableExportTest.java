package com.ats.tableexport;

import com.lowagie.text.pdf.PdfReader;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.DateUtil;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.xssf.usermodel.XSSFSheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class TableExportTest {

    private static TableData tickets() {
        return TableData.builder("Tickets")
                .subtitle("Exported for testing")
                .column("Number")
                .column("Title", 3)
                .column("Comments", 1, Align.RIGHT)
                .column("Created", 1.5f, Align.CENTER)
                .column("Due", 1, Align.CENTER)
                .row("TKT-2026-00001", "Laptop does not turn on", 3L, LocalDateTime.of(2026, 12, 9, 10, 30), LocalDate.of(2026, 12, 10))
                .row("TKT-2026-00002", "الطابعة لا تعمل", 0, LocalDateTime.of(2026, 12, 9, 11, 0), null)
                .build();
    }

    // ------------------------------------------------------------------ Excel

    @Test
    void excelContainsTitleHeaderAndTypedValues() throws Exception {
        byte[] bytes = TableExport.toExcel(tickets());

        try (XSSFWorkbook wb = new XSSFWorkbook(new ByteArrayInputStream(bytes))) {
            XSSFSheet sheet = wb.getSheet("Tickets");
            assertNotNull(sheet);
            assertEquals("Tickets", sheet.getRow(0).getCell(0).getStringCellValue());
            assertEquals("Exported for testing", sheet.getRow(1).getCell(0).getStringCellValue());

            Row header = sheet.getRow(3);
            assertEquals("Number", header.getCell(0).getStringCellValue());
            assertEquals("Due", header.getCell(4).getStringCellValue());

            Row first = sheet.getRow(4);
            assertEquals("TKT-2026-00001", first.getCell(0).getStringCellValue());
            assertEquals(CellType.NUMERIC, first.getCell(2).getCellType());
            assertEquals(3.0, first.getCell(2).getNumericCellValue());
            assertTrue(DateUtil.isCellDateFormatted(first.getCell(3)), "dates are real Excel dates");
            assertEquals(LocalDateTime.of(2026, 12, 9, 10, 30), first.getCell(3).getLocalDateTimeCellValue());

            Row second = sheet.getRow(5);
            assertEquals("الطابعة لا تعمل", second.getCell(1).getStringCellValue());
            assertEquals(CellType.BLANK, second.getCell(4).getCellType());

            assertEquals(5, sheet.getLastRowNum());
            assertEquals(4, sheet.getPaneInformation().getHorizontalSplitPosition(), "header row is frozen");
        }
    }

    @Test
    void excelHasOneSheetPerTableWithUniqueNames() throws Exception {
        TableData a = TableData.builder("Report").column("A").row("1").build();
        TableData b = TableData.builder("Report").column("B").row("2").build();
        TableData c = TableData.builder("Bad/Name:*?").column("C").build();

        try (XSSFWorkbook wb = new XSSFWorkbook(new ByteArrayInputStream(TableExport.toExcel(a, b, c)))) {
            assertEquals(3, wb.getNumberOfSheets());
            assertEquals("Report", wb.getSheetName(0));
            assertEquals("Report (2)", wb.getSheetName(1));
            assertFalse(wb.getSheetName(2).matches(".*[/:*?].*"));
        }
    }

    @Test
    void rightToLeftSheet() throws Exception {
        TableData t = TableData.builder("التذاكر").rightToLeft(true).column("الرقم").row("1").build();
        try (XSSFWorkbook wb = new XSSFWorkbook(new ByteArrayInputStream(TableExport.toExcel(t)))) {
            assertTrue(wb.getSheetAt(0).isRightToLeft());
        }
    }

    // ------------------------------------------------------------------ PDF

    @Test
    void pdfIsValidAndHasPages() throws Exception {
        byte[] bytes = TableExport.toPdf(tickets());

        assertTrue(new String(bytes, 0, 5, StandardCharsets.US_ASCII).startsWith("%PDF"));
        PdfReader reader = new PdfReader(bytes);
        try {
            assertEquals(1, reader.getNumberOfPages());
        } finally {
            reader.close();
        }
    }

    @Test
    void largePdfSpansSeveralPages() throws Exception {
        TableData.Builder builder = TableData.builder("Many rows").column("#").column("Text", 4);
        for (int i = 1; i <= 300; i++) {
            builder.row(i, "Row number " + i);
        }
        PdfReader reader = new PdfReader(TableExport.toPdf(builder.build()));
        try {
            assertTrue(reader.getNumberOfPages() > 1);
        } finally {
            reader.close();
        }
    }

    @Test
    void severalTablesAndEmptyTableInOnePdf() throws Exception {
        TableData empty = TableData.builder("Nothing here").column("A").column("B").build();
        PdfReader reader = new PdfReader(TableExport.toPdf(tickets(), empty));
        try {
            assertTrue(reader.getNumberOfPages() >= 1);
        } finally {
            reader.close();
        }
    }

    // ------------------------------------------------------------------ API rules

    @Test
    void rowMustMatchColumnCount() {
        TableData.Builder b = TableData.builder("T").column("A").column("B");
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> b.row("only one"));
        assertTrue(e.getMessage().contains("2 columns"));
    }

    @Test
    void titleAndColumnsAreRequired() {
        assertThrows(IllegalArgumentException.class, () -> TableData.builder(" "));
        assertThrows(IllegalStateException.class, () -> TableData.builder("T").build());
        assertThrows(IllegalArgumentException.class, () -> TableExport.toExcel());
    }

    @Test
    void rowsAreCopied() {
        List<Object> values = new ArrayList<>(List.of("a"));
        TableData t = TableData.builder("T").column("A").row(values).build();
        values.set(0, "changed");
        assertEquals("a", t.getRows().get(0).get(0));
    }

    @Test
    void formatFromText() {
        assertEquals(ExportFormat.EXCEL, ExportFormat.from("excel"));
        assertEquals(ExportFormat.EXCEL, ExportFormat.from("XLSX"));
        assertEquals(ExportFormat.PDF, ExportFormat.from("pdf"));
        assertEquals("tickets.xlsx", ExportFormat.EXCEL.fileName("tickets"));
        assertThrows(IllegalArgumentException.class, () -> ExportFormat.from("csv"));
    }
}
