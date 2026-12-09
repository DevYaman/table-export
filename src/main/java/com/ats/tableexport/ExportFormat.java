package com.ats.tableexport;

import java.util.Locale;

/** The supported output formats, with the HTTP content type and file extension of each. */
public enum ExportFormat {

    EXCEL("xlsx", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"),
    PDF("pdf", "application/pdf");

    private final String extension;
    private final String contentType;

    ExportFormat(String extension, String contentType) {
        this.extension = extension;
        this.contentType = contentType;
    }

    public String getExtension() { return extension; }

    public String getContentType() { return contentType; }

    /** Builds a file name like {@code tickets-2026-12-09.xlsx}. */
    public String fileName(String baseName) {
        return baseName + "." + extension;
    }

    /** Accepts "excel", "xlsx" or "pdf" (any case). */
    public static ExportFormat from(String value) {
        if (value != null) {
            switch (value.trim().toLowerCase(Locale.ROOT)) {
                case "excel", "xlsx":
                    return EXCEL;
                case "pdf":
                    return PDF;
                default:
                    break;
            }
        }
        throw new IllegalArgumentException("Unknown export format: " + value + " (use excel or pdf)");
    }
}
