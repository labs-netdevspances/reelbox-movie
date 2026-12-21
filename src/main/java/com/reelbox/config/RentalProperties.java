package com.reelbox.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.math.BigDecimal;

/** Business rules, set under reelbox.rental.* in application.properties or as environment variables. */
@ConfigurationProperties("reelbox.rental")
public record RentalProperties(
        @DefaultValue("3") int defaultDays,
        @DefaultValue("14") int maxDays,
        @DefaultValue("1.50") BigDecimal lateFeePerDay,
        @DefaultValue("1") int graceHours,
        @DefaultValue("5") int maxActive) {
}
