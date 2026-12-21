package com.reelbox.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * Stops the app from starting with the "prod" profile while it is still configured like a development copy.
 */
@Component
@Profile("prod")
public class ProductionGuard {

    static final String DEV_SECRET = "dev-insecure-key-change-me";
    static final int MIN_SECRET_LENGTH = 32;

    private static final Logger log = LoggerFactory.getLogger(ProductionGuard.class);

    public ProductionGuard(@Value("${reelbox.secret-key}") String secretKey,
                           @Value("${reelbox.seed.demo-data:true}") boolean demoData,
                           @Value("${server.servlet.session.cookie.secure:false}") boolean secureCookies) {
        List<String> problems = problems(secretKey, demoData);
        if (!problems.isEmpty()) {
            throw new IllegalStateException("Refusing to start in production:\n - " + String.join("\n - ", problems));
        }
        if (!secureCookies) {
            log.warn("SESSION_COOKIE_SECURE=false: login cookies will be sent over plain HTTP. Use this only for a lab.");
        }
    }

    static List<String> problems(String secretKey, boolean demoData) {
        List<String> problems = new ArrayList<>();
        if (secretKey == null || secretKey.equals(DEV_SECRET) || secretKey.length() < MIN_SECRET_LENGTH) {
            problems.add("set SECRET_KEY to a random value of at least " + MIN_SECRET_LENGTH
                    + " characters (for example: openssl rand -base64 48)");
        }
        if (demoData) {
            problems.add("demo accounts with published passwords are enabled; remove reelbox.seed.demo-data=true");
        }
        return problems;
    }
}
