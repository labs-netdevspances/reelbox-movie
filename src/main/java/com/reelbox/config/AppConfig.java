package com.reelbox.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

@Configuration
public class AppConfig {

    /** All timestamps are UTC (as in the original app); tests can swap in a fixed clock. */
    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }
}
