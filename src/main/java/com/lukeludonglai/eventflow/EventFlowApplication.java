package com.lukeludonglai.eventflow;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

@SpringBootApplication
public class EventFlowApplication {

    public static void main(String[] args) {
        SpringApplication.run(
                EventFlowApplication.class, args
        );
    }
}
