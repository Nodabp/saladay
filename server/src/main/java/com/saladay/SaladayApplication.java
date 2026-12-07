package com.saladay;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class SaladayApplication {

    public static void main(String[] args) {
        SpringApplication.run(SaladayApplication.class, args);
    }
}
