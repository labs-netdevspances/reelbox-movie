package com.reelbox.web;

import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Display formats, used by templates as {@code @fmt}. */
@Component("fmt")
public class Fmt {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("MMM dd, yyyy", Locale.US);
    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("MMM dd, yyyy HH:mm", Locale.US);
    private static final DateTimeFormatter MONTH = DateTimeFormatter.ofPattern("MMM yyyy", Locale.US);

    public static String money(Number value) {
        NumberFormat nf = NumberFormat.getCurrencyInstance(Locale.US);
        return nf.format(value == null ? BigDecimal.ZERO : value);
    }

    public static String date(Object value) {
        if (value instanceof LocalDateTime dt) return dt.format(DATE);
        if (value instanceof LocalDate d) return d.format(DATE);
        return "—";
    }

    public static String dateTime(LocalDateTime value) {
        return value == null ? "—" : value.format(DATE_TIME) + " UTC";
    }

    public static String month(LocalDateTime value) {
        return value == null ? "—" : value.format(MONTH);
    }

    public static String plural(long n, String word) {
        return n + " " + word + (n == 1 ? "" : "s");
    }

    // instance methods so templates can call ${@fmt.money(x)}
    public String m(Number value) { return money(value); }
    public String d(Object value) { return date(value); }
    public String dt(LocalDateTime value) { return dateTime(value); }
    public String mon(LocalDateTime value) { return month(value); }
    public String n(long count, String word) { return plural(count, word); }
}
