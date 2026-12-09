package com.ats.tableexport;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.TemporalAccessor;
import java.util.Date;

/** Helpers shared by the exporters. */
final class Values {

    static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private Values() {
    }

    /** Text form of a value, used by the PDF exporter and for measuring Excel column widths. */
    static String text(Object value) {
        if (value == null) {
            return "";
        }
        if (value instanceof LocalDateTime dt) {
            return DATE_TIME.format(dt);
        }
        if (value instanceof LocalDate d) {
            return DATE.format(d);
        }
        if (value instanceof TemporalAccessor) {
            return value.toString();
        }
        if (value instanceof Date d) {
            return new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm").format(d);
        }
        if (value instanceof Boolean b) {
            return b ? "Yes" : "No";
        }
        if (value instanceof Double || value instanceof Float || value instanceof BigDecimal) {
            BigDecimal bd = new BigDecimal(value.toString()).setScale(2, java.math.RoundingMode.HALF_UP).stripTrailingZeros();
            return bd.toPlainString();
        }
        return value.toString();
    }

    /** True when the text contains Arabic letters (shown right to left). */
    static boolean hasArabic(String text) {
        if (text == null) {
            return false;
        }
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if ((c >= '؀' && c <= 'ۿ') || (c >= 'ݐ' && c <= 'ݿ')
                    || (c >= 'ﭐ' && c <= '﷿') || (c >= 'ﹰ' && c <= '﻿')) {
                return true;
            }
        }
        return false;
    }
}
