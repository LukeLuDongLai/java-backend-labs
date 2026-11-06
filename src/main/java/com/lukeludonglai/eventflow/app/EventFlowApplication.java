package com.lukeludonglai.eventflow.app;

import com.lukeludonglai.eventflow.AppConfig;
import com.lukeludonglai.eventflow.cli.EventFlowCli;
import com.lukeludonglai.eventflow.database.JpaEntityManagerFactory;
import com.lukeludonglai.eventflow.domain.Event;
import com.lukeludonglai.eventflow.domain.EventCategory;
import com.lukeludonglai.eventflow.persistence.BookingPersistence;
import com.lukeludonglai.eventflow.persistence.hibernate.HibernateBookingPersistence;

import com.lukeludonglai.eventflow.pricing.PricingPolicy;
import com.lukeludonglai.eventflow.pricing.StandardPricingPolicy;
import com.lukeludonglai.eventflow.repository.BookingRepository;
import com.lukeludonglai.eventflow.repository.EventRepository;
import com.lukeludonglai.eventflow.repository.hibernate.HibernateBookingRepository;
import com.lukeludonglai.eventflow.repository.hibernate.HibernateEventRepository;

import com.lukeludonglai.eventflow.service.BookingService;
import com.lukeludonglai.eventflow.service.EventSearchService;
import com.lukeludonglai.eventflow.service.SalesReportService;
import jakarta.persistence.EntityManagerFactory;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.Scanner;

public class EventFlowApplication {

    public static void main(String[] args) throws Exception{
        try (var context =
                new AnnotationConfigApplicationContext(AppConfig.class)) {
            EventRepository eventRepository =
                    context.getBean(EventRepository.class);

            BookingRepository bookingRepository =
                    context.getBean(BookingRepository.class);

            BookingPersistence bookingPersistence =
                    context.getBean(BookingPersistence.class);

            BookingService bookingService =
                    context.getBean(BookingService.class);

            EventSearchService eventSearchService =
                    context.getBean(EventSearchService.class);

            SalesReportService salesReportService =
                    context.getBean(SalesReportService.class);

            Clock clock = context.getBean(Clock.class);

            loadDemoData(eventRepository, clock);

            Scanner scanner = new Scanner(System.in);

            EventFlowCli cli = new EventFlowCli(
                    eventSearchService,
                    bookingService,
                    salesReportService,
                    scanner
            );

            cli.run();

        }
    }

    private static void loadDemoData(
            EventRepository eventRepository,
            Clock clock
    ){
        ZoneId madrid = ZoneId.of("Europe/Madrid");
        ZonedDateTime now = Instant.now(clock).atZone(madrid);

        Event javaMeetup = new Event(
                "Barcelona Java Meetup",
                EventCategory.TECH,
                now.plusDays(10)
                        .withHour(18)
                        .withMinute(0)
                        .withSecond(0)
                        .withNano(0),
                new BigDecimal("20.00"),
                50
        );

        Event musicNight = new Event(
                "Barcelona Music Night",
                EventCategory.MUSIC,
                now.plusDays(20)
                        .withHour(21)
                        .withMinute(0)
                        .withSecond(0)
                        .withNano(0),
                new BigDecimal("45.00"),
                100
        );

        Event springConference = new Event(
                "Spring Backend Conference",
                EventCategory.TECH,
                now.plusDays(30)
                        .withHour(9)
                        .withMinute(30)
                        .withSecond(0)
                        .withNano(0),
                new BigDecimal("35.00"),
                80
        );

        javaMeetup.publish();
        musicNight.publish();
        springConference.publish();

        eventRepository.save(javaMeetup);
        eventRepository.save(musicNight);
        eventRepository.save(springConference);
    }
}
