package com.ats.tableexport;

import com.lowagie.text.Document;
import com.lowagie.text.DocumentException;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.PageSize;
import com.lowagie.text.Phrase;
import com.lowagie.text.Rectangle;
import com.lowagie.text.pdf.BaseFont;
import com.lowagie.text.pdf.ColumnText;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfPageEventHelper;
import com.lowagie.text.pdf.PdfWriter;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Writes tables to a PDF document, one after another.
 * Uses the embedded DejaVu Sans font so Arabic and other non-Latin text is shown correctly.
 */
final class PdfExporter {

    private static final String FONT_DIR = "/com/ats/tableexport/fonts/";
    private static final Color HEADER_BG = new Color(0x16, 0x21, 0x3a);
    private static final Color STRIPE_BG = new Color(0xF4, 0xF6, 0xFA);
    private static final Color BORDER = new Color(0xD9, 0xDE, 0xE7);
    private static final Color MUTED = new Color(0x6B, 0x72, 0x80);

    private PdfExporter() {
    }

    static byte[] export(List<TableData> tables) {
        boolean landscape = tables.stream().anyMatch(PdfExporter::wantsLandscape);
        Document document = new Document(landscape ? PageSize.A4.rotate() : PageSize.A4, 36, 36, 40, 44);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try {
            Fonts fonts = new Fonts();
            PdfWriter writer = PdfWriter.getInstance(document, out);
            writer.setPageEvent(new Footer(fonts.small));
            document.addTitle(tables.get(0).getTitle());
            document.addCreator("table-export");
            document.open();

            for (int i = 0; i < tables.size(); i++) {
                TableData table = tables.get(i);
                if (i > 0) {
                    document.add(spacer(18));
                }
                document.add(textBlock(table.getTitle(), fonts.title, table.isRightToLeft(), 2));
                if (table.getSubtitle() != null) {
                    document.add(textBlock(table.getSubtitle(), fonts.subtitle, table.isRightToLeft(), 2));
                }
                document.add(dataTable(table, fonts));
            }
            document.close();
            return out.toByteArray();
        } catch (DocumentException | IOException e) {
            throw new TableExportException("Could not create the PDF file", e);
        } finally {
            if (document.isOpen()) {
                document.close();
            }
        }
    }

    private static boolean wantsLandscape(TableData t) {
        return t.getLandscape() != null ? t.getLandscape() : t.getColumns().size() > 6;
    }

    private static PdfPTable dataTable(TableData table, Fonts fonts) {
        List<Column> columns = table.getColumns();
        float[] widths = new float[columns.size()];
        for (int i = 0; i < widths.length; i++) {
            widths[i] = columns.get(i).width();
        }
        PdfPTable pdfTable = new PdfPTable(widths);
        pdfTable.setWidthPercentage(100);
        pdfTable.setSpacingBefore(8);
        pdfTable.setHeaderRows(1);            // header is repeated on every page
        pdfTable.setSplitLate(false);
        if (table.isRightToLeft()) {
            pdfTable.setRunDirection(PdfWriter.RUN_DIRECTION_RTL);
        }

        for (Column column : columns) {
            PdfPCell cell = cell(column.header(), fonts.header, column.align(), table.isRightToLeft());
            cell.setBackgroundColor(HEADER_BG);
            cell.setBorderColor(HEADER_BG);
            pdfTable.addCell(cell);
        }

        if (table.getRows().isEmpty()) {
            PdfPCell empty = cell("No data", fonts.subtitle, Align.CENTER, false);
            empty.setColspan(columns.size());
            empty.setPadding(10);
            pdfTable.addCell(empty);
            return pdfTable;
        }

        int index = 0;
        for (List<Object> row : table.getRows()) {
            boolean striped = index++ % 2 == 1;
            for (int c = 0; c < columns.size(); c++) {
                PdfPCell cell = cell(Values.text(row.get(c)), fonts.body, columns.get(c).align(), table.isRightToLeft());
                if (striped) {
                    cell.setBackgroundColor(STRIPE_BG);
                }
                pdfTable.addCell(cell);
            }
        }
        return pdfTable;
    }

    private static PdfPCell cell(String text, Font font, Align align, boolean tableRtl) {
        PdfPCell cell = new PdfPCell(new Phrase(text, font));
        cell.setPadding(5);
        cell.setBorderColor(BORDER);
        cell.setBorderWidth(0.5f);
        cell.setVerticalAlignment(Element.ALIGN_TOP);
        cell.setHorizontalAlignment(switch (align) {
            case LEFT -> Element.ALIGN_LEFT;
            case CENTER -> Element.ALIGN_CENTER;
            case RIGHT -> Element.ALIGN_RIGHT;
        });
        // Arabic text must be laid out right to left so the letters join correctly.
        if (tableRtl || Values.hasArabic(text)) {
            cell.setRunDirection(PdfWriter.RUN_DIRECTION_RTL);
        }
        return cell;
    }

    /** A borderless one-cell table: unlike a Paragraph it supports right-to-left text. */
    private static PdfPTable textBlock(String text, Font font, boolean rtl, float paddingBottom) {
        PdfPTable block = new PdfPTable(1);
        block.setWidthPercentage(100);
        PdfPCell cell = new PdfPCell(new Phrase(text, font));
        cell.setBorder(Rectangle.NO_BORDER);
        cell.setPadding(0);
        cell.setPaddingBottom(paddingBottom);
        if (rtl || Values.hasArabic(text)) {
            cell.setRunDirection(PdfWriter.RUN_DIRECTION_RTL);
        }
        block.addCell(cell);
        return block;
    }

    private static PdfPTable spacer(float height) {
        PdfPTable spacer = new PdfPTable(1);
        spacer.setWidthPercentage(100);
        PdfPCell cell = new PdfPCell(new Phrase(" "));
        cell.setBorder(Rectangle.NO_BORDER);
        cell.setFixedHeight(height);
        spacer.addCell(cell);
        return spacer;
    }

    /** "Page n" and the generation time at the bottom of every page. */
    private static final class Footer extends PdfPageEventHelper {
        private final Font font;
        private final String generated = "Generated " + Values.DATE_TIME.format(LocalDateTime.now());

        Footer(Font font) {
            this.font = font;
        }

        @Override
        public void onEndPage(PdfWriter writer, Document document) {
            float y = document.bottom() - 20;
            ColumnText.showTextAligned(writer.getDirectContent(), Element.ALIGN_LEFT,
                    new Phrase(generated, font), document.left(), y, 0);
            ColumnText.showTextAligned(writer.getDirectContent(), Element.ALIGN_RIGHT,
                    new Phrase("Page " + writer.getPageNumber(), font), document.right(), y, 0);
        }
    }

    private static final class Fonts {
        final Font title;
        final Font subtitle;
        final Font header;
        final Font body;
        final Font small;

        Fonts() throws IOException, DocumentException {
            BaseFont regular = load("DejaVuSans.ttf");
            BaseFont bold = load("DejaVuSans-Bold.ttf");
            title = new Font(bold, 14, Font.NORMAL, new Color(0x1f, 0x29, 0x37));
            subtitle = new Font(regular, 9, Font.NORMAL, MUTED);
            header = new Font(bold, 9, Font.NORMAL, Color.WHITE);
            body = new Font(regular, 9, Font.NORMAL, Color.BLACK);
            small = new Font(regular, 8, Font.NORMAL, MUTED);
        }

        private static BaseFont load(String file) throws IOException, DocumentException {
            try (InputStream in = PdfExporter.class.getResourceAsStream(FONT_DIR + file)) {
                if (in == null) {
                    throw new IOException("Font not found in the library: " + file);
                }
                byte[] bytes = in.readAllBytes();
                // IDENTITY_H + embedded = every Unicode character is available, including Arabic.
                return BaseFont.createFont(file, BaseFont.IDENTITY_H, BaseFont.EMBEDDED, true, bytes, null);
            }
        }
    }
}
