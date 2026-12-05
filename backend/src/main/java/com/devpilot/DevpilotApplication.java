package com.devpilot;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;

@SpringBootApplication
@EnableAsync
public class DevpilotApplication {
    public static void main(String[] args) {
        SpringApplication.run(DevpilotApplication.class, args);
    }
}
