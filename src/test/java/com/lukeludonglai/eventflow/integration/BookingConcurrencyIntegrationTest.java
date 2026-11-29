package com.lukeludonglai.eventflow.integration;

import com.lukeludonglai.eventflow.domain.Event;
import com.lukeludonglai.eventflow.domain.EventCategory;
import com.lukeludonglai.eventflow.exception.InsufficientTicketsException;
import com.lukeludonglai.eventflow.repository.EventRepository;
import com.lukeludonglai.eventflow.service.BookingService;

import jakarta.persistence.OptimisticLockException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
class BookingConcurrencyIntegrationTest {

    private static final int CAPACITY = 3;
    private static final int BOOKING_ATTEMPTS = 8;

    @Autowired
    private BookingService bookingService;

    @Autowired
    private EventRepository eventRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private Clock clock;

    private UUID createdEventId;

    @AfterEach
    void cleanUp() {
        if (createdEventId != null) {
            jdbcTemplate.update(
                    "DELETE FROM bookings WHERE event_id = ?",
                    createdEventId
            );

            eventRepository.deleteById(createdEventId);
        }
    }

    @Test
    void shouldNotOversellWhenUsersBookConcurrently()
            throws Exception {

        // Arrange: create an event with 3 tickets
        Event event = new Event(
                "Concurrency Test Event",
                EventCategory.TECH,
                ZonedDateTime.now(clock).plusDays(30),
                new BigDecimal("20.00"),
                CAPACITY
        );

        event.publish();

        Event savedEvent = eventRepository.saveAndFlush(event);
        createdEventId = savedEvent.getId();

        // Prepare concurrent requests
        ExecutorService executor =
                Executors.newFixedThreadPool(BOOKING_ATTEMPTS);

        CountDownLatch readyLatch =
                new CountDownLatch(BOOKING_ATTEMPTS);

        CountDownLatch startLatch = new CountDownLatch(1);

        List<Future<Boolean>> futures = new ArrayList<>();

        try {
            for (int i = 0; i < BOOKING_ATTEMPTS; i++) {
                final int customerId = i;

                futures.add(executor.submit(() -> {
                    readyLatch.countDown();
                    startLatch.await();

                    try {
                        bookingService.createBooking(
                                savedEvent.getId(),
                                "customer" + customerId + "@example.com",
                                1
                        );
                        System.out.println("Customer " + customerId + " Booking passed");
                        return true;

                    } catch (InsufficientTicketsException e) {
                        System.out.println("Customer " + customerId + " Booking failed: Insufficient tickets");
                        return false;

                    } catch (RuntimeException e) {
                        if (isOptimisticLockFailure(e)) {
                            System.out.println("Customer " + customerId + " Booking failed: Optimistic lock conflict");
                            return false;
                        }
                        throw e;
                    }
                }));
            }

            // Wait until every worker is ready
            assertTrue(
                    readyLatch.await(10, TimeUnit.SECONDS),
                    "All booking threads should be ready"
            );

            // Release all workers at approximately the same time
            startLatch.countDown();

            int successfulBookings = 0;

            for (Future<Boolean> future : futures) {
                if (future.get(30, TimeUnit.SECONDS)) {
                    successfulBookings++;
                }
            }

            // Query committed database state
            Event reloadedEvent = eventRepository
                    .findById(createdEventId)
                    .orElseThrow();

            Long persistedBookings = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM bookings WHERE event_id = ?",
                    Long.class,
                    createdEventId
            );

            int successes = successfulBookings;

            assertAll(
                    () -> assertTrue(
                            successes >= 1,
                            "At least one booking should succeed"
                    ),
                    () -> assertTrue(
                            successes <= CAPACITY,
                            "Successful bookings must not exceed capacity"
                    ),
                    () -> assertEquals(
                            CAPACITY - successes,
                            reloadedEvent.getAvailableTickets(),
                            "Remaining tickets must match successful bookings"
                    ),
                    () -> assertEquals(
                            (long) successes,
                            persistedBookings.longValue(),
                            "Only successful bookings should be persisted"
                    )
            );

            System.out.println(
                    "Successful bookings: " + successes
                            + ", Failed attempts: "
                            + (BOOKING_ATTEMPTS - successes)
                            + ", Remaining tickets: "
                            + reloadedEvent.getAvailableTickets()
            );

        } finally {
            startLatch.countDown();
            executor.shutdownNow();

            assertTrue(
                    executor.awaitTermination(10, TimeUnit.SECONDS),
                    "Executor should terminate"
            );
        }
    }

    private boolean isOptimisticLockFailure(Throwable throwable) {
        Throwable current = throwable;

        while (current != null) {
            if (current instanceof OptimisticLockingFailureException
                    || current instanceof OptimisticLockException) {
                return true;
            }

            current = current.getCause();
        }

        return false;
    }
}
