package com.medipulse;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;

@SpringBootApplication
@EnableAsync
public class     MediPulseApplication {

    public static void main(String[] args) {
        SpringApplication.run(MediPulseApplication.class, args);
    }
}
