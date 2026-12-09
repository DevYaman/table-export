package com.ats.tableexport;

import java.util.List;

/**
 * Entry point of the library.
 *
 * <pre>{@code
 * byte[] xlsx = TableExport.toExcel(table);              // one sheet per table
 * byte[] pdf  = TableExport.toPdf(table);                // tables one after another
 * byte[] file = TableExport.export(ExportFormat.from("pdf"), table1, table2);
 * }</pre>
 */
public final class TableExport {

    private TableExport() {
    }

    public static byte[] toExcel(TableData... tables) {
        return ExcelExporter.export(check(tables));
    }

    public static byte[] toExcel(List<TableData> tables) {
        return toExcel(tables.toArray(new TableData[0]));
    }

    public static byte[] toPdf(TableData... tables) {
        return PdfExporter.export(check(tables));
    }

    public static byte[] toPdf(List<TableData> tables) {
        return toPdf(tables.toArray(new TableData[0]));
    }

    public static byte[] export(ExportFormat format, TableData... tables) {
        return switch (format) {
            case EXCEL -> toExcel(tables);
            case PDF -> toPdf(tables);
        };
    }

    public static byte[] export(ExportFormat format, List<TableData> tables) {
        return export(format, tables.toArray(new TableData[0]));
    }

    private static List<TableData> check(TableData[] tables) {
        if (tables == null || tables.length == 0) {
            throw new IllegalArgumentException("At least one table is required");
        }
        for (TableData t : tables) {
            if (t == null) {
                throw new IllegalArgumentException("Tables cannot be null");
            }
        }
        return List.of(tables);
    }
}
