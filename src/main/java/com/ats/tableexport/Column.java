package com.ats.tableexport;

import java.util.Objects;

/**
 * A table column.
 *
 * @param header text shown in the header row
 * @param width  relative width used in PDF (e.g. 1 = normal, 3 = three times wider); Excel sizes columns to their content
 * @param align  horizontal alignment of the values
 */
public record Column(String header, float width, Align align) {

    public Column {
        Objects.requireNonNull(header, "header");
        Objects.requireNonNull(align, "align");
        if (width <= 0) {
            throw new IllegalArgumentException("Column width must be positive: " + header);
        }
    }

    public static Column of(String header) {
        return new Column(header, 1f, Align.LEFT);
    }
}
