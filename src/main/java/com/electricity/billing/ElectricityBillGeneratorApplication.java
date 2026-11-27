package com.electricity.billing;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Electricity Bill Generator - web application.
 *
 * <p>Spring Boot port of the original Java console mini project. The progressive
 * slab billing algorithm from the console version is preserved verbatim inside
 * {@link com.electricity.billing.service.BillingService}.</p>
 */
@SpringBootApplication
public class ElectricityBillGeneratorApplication {

    public static void main(String[] args) {
        SpringApplication.run(ElectricityBillGeneratorApplication.class, args);
    }
}
