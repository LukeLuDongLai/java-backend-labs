package com.lukeludonglai.eventflow;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

import com.lukeludonglai.eventflow.service.EventTimeService;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;

public class SpringEntryPoint {

    public static void main(String[] args) {

        try (var context =
                     new AnnotationConfigApplicationContext(AppConfig.class)) {

            EventTimeService service = context.getBean(EventTimeService.class);

            Instant tom = Instant.now().plus(1, ChronoUnit.DAYS);


            System.out.println(service.isUpcoming(tom));
        }
    }
}