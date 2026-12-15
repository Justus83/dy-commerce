package com.dycommerce;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class DyCommerceApplication {
    public static void main(String[] args) {
        SpringApplication.run(DyCommerceApplication.class, args);
    }
}
