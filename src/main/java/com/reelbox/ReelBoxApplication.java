package com.reelbox;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class ReelBoxApplication {
    public static void main(String[] args) {
        SpringApplication.run(ReelBoxApplication.class, args);
    }
}
