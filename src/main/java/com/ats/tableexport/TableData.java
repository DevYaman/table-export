package com.ats.tableexport;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * The data to export: a title, an optional subtitle, columns and rows.
 * Build it with {@link #builder(String)}:
 *
 * <pre>{@code
 * TableData table = TableData.builder("Tickets")
 *         .subtitle("Exported on 2026-12-09")
 *         .column("Number")
 *         .column("Title", 3)
 *         .column("Created", 1.5f, Align.CENTER)
 *         .row("TKT-2026-00001", "Laptop does not turn on", LocalDateTime.now())
 *         .build();
 * }</pre>
 *
 * Supported cell values: String, numbers, Boolean, LocalDate, LocalDateTime, java.util.Date, enums
 * and null (empty cell). Anything else is written with {@code toString()}.
 */
public final class TableData {

    private final String title;
    private final String subtitle;
    private final List<Column> columns;
    private final List<List<Object>> rows;
    private final boolean rightToLeft;
    private final Boolean landscape;

    private TableData(Builder b) {
        this.title = b.title;
        this.subtitle = b.subtitle;
        this.columns = List.copyOf(b.columns);
        List<List<Object>> copy = new ArrayList<>(b.rows.size());
        for (List<Object> row : b.rows) {
            copy.add(Collections.unmodifiableList(new ArrayList<>(row)));
        }
        this.rows = Collections.unmodifiableList(copy);
        this.rightToLeft = b.rightToLeft;
        this.landscape = b.landscape;
    }

    public static Builder builder(String title) {
        return new Builder(title);
    }

    public String getTitle() { return title; }

    /** May be null. */
    public String getSubtitle() { return subtitle; }

    public List<Column> getColumns() { return columns; }

    public List<List<Object>> getRows() { return rows; }

    /** True for Arabic (or other right-to-left) tables: columns run from right to left. */
    public boolean isRightToLeft() { return rightToLeft; }

    /** PDF page orientation; null means automatic (landscape when there are more than 6 columns). */
    public Boolean getLandscape() { return landscape; }

    public static final class Builder {
        private final String title;
        private String subtitle;
        private final List<Column> columns = new ArrayList<>();
        private final List<List<Object>> rows = new ArrayList<>();
        private boolean rightToLeft;
        private Boolean landscape;

        private Builder(String title) {
            if (title == null || title.isBlank()) {
                throw new IllegalArgumentException("Table title is required");
            }
            this.title = title.trim();
        }

        public Builder subtitle(String subtitle) {
            this.subtitle = (subtitle == null || subtitle.isBlank()) ? null : subtitle.trim();
            return this;
        }

        public Builder column(String header) {
            return column(Column.of(header));
        }

        public Builder column(String header, float width) {
            return column(new Column(header, width, Align.LEFT));
        }

        public Builder column(String header, float width, Align align) {
            return column(new Column(header, width, align));
        }

        public Builder column(Column column) {
            if (!rows.isEmpty()) {
                throw new IllegalStateException("Add all columns before adding rows");
            }
            columns.add(Objects.requireNonNull(column, "column"));
            return this;
        }

        /** Adds one row; the number of values must match the number of columns. */
        public Builder row(Object... values) {
            return row(values == null ? List.of() : Arrays.asList(values));
        }

        public Builder row(List<?> values) {
            if (columns.isEmpty()) {
                throw new IllegalStateException("Add columns before adding rows");
            }
            if (values == null || values.size() != columns.size()) {
                throw new IllegalArgumentException("Row " + (rows.size() + 1) + " has "
                        + (values == null ? 0 : values.size()) + " values but the table has " + columns.size() + " columns");
            }
            rows.add(new ArrayList<>(values));
            return this;
        }

        public Builder rightToLeft(boolean rightToLeft) {
            this.rightToLeft = rightToLeft;
            return this;
        }

        public Builder landscape(boolean landscape) {
            this.landscape = landscape;
            return this;
        }

        public TableData build() {
            if (columns.isEmpty()) {
                throw new IllegalStateException("A table needs at least one column");
            }
            return new TableData(this);
        }
    }
}
