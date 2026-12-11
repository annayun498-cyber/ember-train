package com.embertrain;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class EmberTrainApplication {
    public static void main(String[] args) {
        SpringApplication.run(EmberTrainApplication.class, args);
    }
}
