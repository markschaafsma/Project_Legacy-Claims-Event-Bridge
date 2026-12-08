package com.portfolio.claimsproducer;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Reads the legacy claims table from the outside (read-only, own schema for
 * its own state) and publishes changes to Kafka as Avro events. Has no
 * relationship to legacy-simulator's codebase — deliberately, since in a
 * real integration project you rarely get to touch the legacy team's code.
 */
@SpringBootApplication
@EnableScheduling
public class ClaimsProducerApplication {

    public static void main(String[] args) {
        SpringApplication.run(ClaimsProducerApplication.class, args);
    }
}
