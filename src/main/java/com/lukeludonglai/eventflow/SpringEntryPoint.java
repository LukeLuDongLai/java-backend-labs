package com.lukeludonglai.eventflow;

import java.time.Clock;

import org.springframework.context.annotation.AnnotationConfigApplicationContext;

public class SpringEntryPoint {

    public static void main(String[] args) {

        try (var context =
                     new AnnotationConfigApplicationContext(AppConfig.class)) {

            Clock clock = context.getBean(Clock.class);

            System.out.println("Spring Container started!");
            System.out.println("Current time: " + clock.instant());
        }
    }
}