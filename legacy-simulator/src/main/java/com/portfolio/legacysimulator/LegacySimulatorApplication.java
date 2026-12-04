package com.portfolio.legacysimulator;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Stands in for a legacy claims system: a database with claim records that
 * change over time via an internal batch job. Deliberately has NO REST API
 * and NO event publishing — that's the point. Week 2's poller/producer
 * service reads this database from the outside, the way a real integration
 * team would have to.
 */
@SpringBootApplication
@EnableScheduling
public class LegacySimulatorApplication {

    public static void main(String[] args) {
        SpringApplication.run(LegacySimulatorApplication.class, args);
    }
}
