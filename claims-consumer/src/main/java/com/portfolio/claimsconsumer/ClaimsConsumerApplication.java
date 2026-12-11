package com.portfolio.claimsconsumer;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Consumes claim-status-changed events from Kafka, builds a denormalized
 * read model, and exposes it over REST. Owns its own "readmodel" schema —
 * never touches the legacy "public" schema or the producer's "integration"
 * schema.
 */
@SpringBootApplication
public class ClaimsConsumerApplication {

    public static void main(String[] args) {
        SpringApplication.run(ClaimsConsumerApplication.class, args);
    }
}
