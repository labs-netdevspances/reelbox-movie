package com.reelbox.service;

import com.reelbox.config.RentalProperties;
import com.reelbox.domain.Rental;
import com.reelbox.web.Fmt;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;

/**
 * Time-dependent rental facts: lateness, fees and status. Also used by templates as {@code @fees}.
 */
@Component("fees")
public class LateFees {

    private final Clock clock;
    private final RentalProperties props;

    public LateFees(Clock clock, RentalProperties props) {
        this.clock = clock;
        this.props = props;
    }

    public LocalDateTime now() {
        return LocalDateTime.now(clock);
    }

    public int daysLate(Rental r) {
        return daysLate(r, null);
    }

    /** Days late after the grace period; any part of a day counts as a full day. */
    public int daysLate(Rental r, LocalDateTime asOf) {
        LocalDateTime end = r.getReturnedAt() != null ? r.getReturnedAt() : (asOf != null ? asOf : now());
        Duration late = Duration.between(r.getDueAt().plusHours(props.graceHours()), end);
        if (late.isZero() || late.isNegative()) return 0;
        long days = late.toDays();
        return (int) (late.minusDays(days).isZero() ? days : days + 1);
    }

    public BigDecimal computeLateFee(Rental r, LocalDateTime asOf) {
        return props.lateFeePerDay().multiply(BigDecimal.valueOf(daysLate(r, asOf))).setScale(2, RoundingMode.HALF_UP);
    }

    /** Final fee for a returned rental, running total for an active one. */
    public BigDecimal accrued(Rental r) {
        return r.isReturned() ? r.getLateFee() : computeLateFee(r, null);
    }

    public boolean isOverdue(Rental r) {
        return !r.isReturned() && now().isAfter(r.getDueAt());
    }

    public String status(Rental r) {
        if (r.isReturned()) return r.isFeeOutstanding() ? "returned (fee due)" : "returned";
        return isOverdue(r) ? "overdue" : "active";
    }

    /** Bootstrap colour for the status badge. */
    public String badge(Rental r) {
        return switch (status(r)) {
            case "active" -> "primary";
            case "overdue" -> "danger";
            case "returned" -> "success";
            default -> "warning";
        };
    }

    /** Share of the rental period already used, 0 to 100. */
    public int progress(Rental r) {
        long total = Duration.between(r.getRentedAt(), r.getDueAt()).getSeconds();
        long used = Duration.between(r.getRentedAt(), now()).getSeconds();
        return total <= 0 ? 100 : (int) Math.max(0, Math.min(100, Math.round(100.0 * used / total)));
    }

    /** "Due in 3 days · Dec 23, 2026", or "2 days overdue · $3.00 late fee so far". */
    public String dueLabel(Rental r) {
        if (isOverdue(r)) {
            int d = daysLate(r);
            return d + " day" + (d == 1 ? "" : "s") + " overdue · " + Fmt.money(accrued(r)) + " late fee so far";
        }
        Duration left = Duration.between(now(), r.getDueAt());
        long days = left.toDays(), hours = left.toHoursPart(), minutes = left.toMinutesPart();
        if (days >= 3) return "Due in " + days + " days · " + Fmt.date(r.getDueAt());
        if (days >= 1) return "Due in " + days + "d " + hours + "h · " + Fmt.date(r.getDueAt());
        return "Due in " + hours + "h " + minutes + "m · " + Fmt.dateTime(r.getDueAt());
    }
}
