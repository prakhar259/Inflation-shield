package com.inflationshield;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class InflationShieldApplication {

    public static void main(String[] args) {
        SpringApplication.run(InflationShieldApplication.class, args);
    }
}
