package com.ats.tableexport;

/** Thrown when a file could not be generated. */
public class TableExportException extends RuntimeException {

    public TableExportException(String message, Throwable cause) {
        super(message, cause);
    }
}
