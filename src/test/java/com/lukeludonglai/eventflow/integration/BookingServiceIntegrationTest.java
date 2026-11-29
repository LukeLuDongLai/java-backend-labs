
package com.lukeludonglai.eventflow.integration;

import com.lukeludonglai.eventflow.domain.*;
import com.lukeludonglai.eventflow.repository.BookingRepository;
import com.lukeludonglai.eventflow.repository.EventRepository;
import com.lukeludonglai.eventflow.service.BookingService;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.AfterEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.jdbc.core.JdbcTemplate;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.ZonedDateTime;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;


@SpringBootTest
@ActiveProfiles("test")
class BookingServiceIntegrationTest {

    @Autowired
    private BookingService bookingService;

    @Autowired
    private EventRepository eventRepository;

    @Autowired
    private BookingRepository bookingRepository;

    @Autowired
    private Clock clock;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private UUID createdEventId;
    private UUID createdBookingId;

    @AfterEach
    void cleanUp() {
        if (createdBookingId != null) {
            bookingRepository.deleteById(createdBookingId);
        }

        if (createdEventId != null) {
            eventRepository.deleteById(createdEventId);
        }
    }

    @Test
    void createBooking_shouldPersistBookingAndReduceTickets() {

        // Arrange: create an event with 10 tickets
        Event event = new Event(
                "Integration Test Concert",
                EventCategory.MUSIC,
                ZonedDateTime.now(clock).plusDays(30),
                new BigDecimal("20.00"),
                10
        );

        event.publish();

        Event savedEvent = eventRepository.saveAndFlush(event);
        createdEventId = savedEvent.getId();

        // Act: book 2 tickets
        Booking booking = bookingService.createBooking(
                savedEvent.getId(),
                "test@example.com",
                2
        );

        createdBookingId = booking.getId();

        // Assert: query the database again
        Event reloadedEvent = eventRepository
                .findById(savedEvent.getId())
                .orElseThrow();

        Booking reloadedBooking = bookingRepository
                .findById(booking.getId())
                .orElseThrow();

        assertEquals(8, reloadedEvent.getAvailableTickets());
        assertEquals(BookingStatus.CONFIRMED,
                reloadedBooking.getStatus());
        assertEquals(2, reloadedBooking.getQuantity());
        assertEquals(savedEvent.getId(),
                reloadedBooking.getEventId());
    }


    @Test
    void cancelBooking_shouldRestoreTickets() {

        // Arrange: create an event with 10 tickets
        Event event = new Event(
                "Cancellation Test Concert",
                EventCategory.MUSIC,
                ZonedDateTime.now(clock).plusDays(30),
                new BigDecimal("20.00"),
                10
        );

        event.publish();

        Event savedEvent = eventRepository.saveAndFlush(event);
        createdEventId = savedEvent.getId();

        // Arrange: book 2 tickets
        Booking booking = bookingService.createBooking(
                savedEvent.getId(),
                "test@example.com",
                2
        );

        createdBookingId = booking.getId();

        Event eventAfterBooking = eventRepository
                .findById(savedEvent.getId())
                .orElseThrow();

        assertEquals(8, eventAfterBooking.getAvailableTickets());

        // Act: cancel the booking
        bookingService.cancelBooking(booking.getId());

        // Assert: reload both entities from the database
        Event eventAfterCancellation = eventRepository
                .findById(savedEvent.getId())
                .orElseThrow();

        Booking cancelledBooking = bookingRepository
                .findById(booking.getId())
                .orElseThrow();

        assertEquals(
                10,
                eventAfterCancellation.getAvailableTickets()
        );

        assertEquals(
                BookingStatus.CANCELLED,
                cancelledBooking.getStatus()
        );
    }

    @Test
    void createBooking_shouldRollbackWhenBookingInsertFails() {

        // Arrange: create an event with 10 available tickets
        Event event = new Event(
                "Rollback Test Concert",
                EventCategory.MUSIC,
                ZonedDateTime.now(clock).plusDays(30),
                new BigDecimal("20.00"),
                10
        );

        event.publish();

        Event savedEvent = eventRepository.saveAndFlush(event);
        createdEventId = savedEvent.getId();

        // Make PostgreSQL reject bookings with this email
        jdbcTemplate.execute("""
            ALTER TABLE bookings
            ADD CONSTRAINT ck_test_reject_booking
            CHECK (customer_email <> 'rollback-test@example.com')
            """);

        try {
            // Act: booking should fail at the database level
            RuntimeException exception = assertThrows(
                    RuntimeException.class,
                    () -> bookingService.createBooking(
                            savedEvent.getId(),
                            "rollback-test@example.com",
                            2
                    )
            );

            // Verify the failure came from our DB constraint
            Throwable rootCause = exception;

            while (rootCause.getCause() != null) {
                rootCause = rootCause.getCause();
            }

            assertTrue(
                    rootCause.getMessage() != null
                            && rootCause.getMessage()
                            .contains("ck_test_reject_booking"),
                    "Expected database constraint violation: " + rootCause
            );

            // Assert: ticket reservation was rolled back
            Event reloadedEvent = eventRepository
                    .findById(savedEvent.getId())
                    .orElseThrow();

            assertEquals(10, reloadedEvent.getAvailableTickets());

            // Assert: no booking was persisted for this event
            Long bookingCount = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM bookings WHERE event_id = ?",
                    Long.class,
                    savedEvent.getId()
            );

            assertEquals(0L, bookingCount);

        } finally {
            // Remove the temporary test-only constraint
            jdbcTemplate.execute("""
                ALTER TABLE bookings
                DROP CONSTRAINT IF EXISTS ck_test_reject_booking
                """);
        }
    }

}
