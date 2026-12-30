package com.unstoppable.fitness.admin;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;

@SpringBootApplication
@ConfigurationPropertiesScan
@EnableMethodSecurity
@EnableScheduling
public class UnstoppableGymAdminSiteApplication {

    public static void main(String[] args) {
        SpringApplication.run(UnstoppableGymAdminSiteApplication.class, args);
    }

}
