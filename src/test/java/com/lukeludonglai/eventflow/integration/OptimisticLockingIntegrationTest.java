package com.lukeludonglai.eventflow.integration;

import com.lukeludonglai.eventflow.domain.Event;
import com.lukeludonglai.eventflow.domain.EventCategory;
import com.lukeludonglai.eventflow.repository.EventRepository;

import jakarta.persistence.OptimisticLockException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.ZonedDateTime;
import java.util.UUID;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
class OptimisticLockingIntegrationTest {

    @Autowired
    private EventRepository eventRepository;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @Autowired
    private Clock clock;

    private UUID createdEventId;

    @AfterEach
    void cleanUp() {
        if (createdEventId != null) {
            eventRepository.deleteById(createdEventId);
        }
    }

    @Test
    void shouldRejectStaleUpdate() throws Exception {

        // Arrange: create an Event with 3 available tickets
        Event event = new Event(
                "Optimistic Locking Test",
                EventCategory.TECH,
                ZonedDateTime.now(clock).plusDays(30),
                new BigDecimal("20.00"),
                3
        );

        event.publish();

        Event savedEvent = eventRepository.saveAndFlush(event);
        createdEventId = savedEvent.getId();

        Long initialVersion = savedEvent.getVersion();
        assertNotNull(initialVersion);

        // Each thread uses its own Spring-managed transaction
        TransactionTemplate transactionTemplate =
                new TransactionTemplate(transactionManager);

        CountDownLatch aHasRead = new CountDownLatch(1);
        CountDownLatch bHasRead = new CountDownLatch(1);
        CountDownLatch aFinished = new CountDownLatch(1);

        ExecutorService executor = Executors.newFixedThreadPool(2);

        try {
            // Transaction A
            Future<?> futureA = executor.submit(() -> {

                try {
                    transactionTemplate.executeWithoutResult(status -> {

                        Event eventA = eventRepository
                                .findById(createdEventId)
                                .orElseThrow();

                        assertEquals(
                                initialVersion,
                                eventA.getVersion()
                        );

                        System.out.println(
                                "A read version: " + eventA.getVersion()
                        );

                        aHasRead.countDown();

                        // Wait until B has also read the old version
                        await(bHasRead);

                        eventA.reserveTickets(1);

                        // Spring commits after this callback returns
                    });

                    System.out.println("A committed successfully");

                } finally {
                    // Signal only after A's transaction has finished
                    aFinished.countDown();
                }
            });

            // Transaction B
            Future<Throwable> futureB = executor.submit(() -> {

                try {
                    transactionTemplate.executeWithoutResult(status -> {

                        // Ensure A has read the original Event
                        await(aHasRead);

                        Event eventB = eventRepository
                                .findById(createdEventId)
                                .orElseThrow();

                        assertEquals(
                                initialVersion,
                                eventB.getVersion()
                        );

                        System.out.println(
                                "B read version: " + eventB.getVersion()
                        );

                        bHasRead.countDown();

                        // Wait until A has committed
                        await(aFinished);

                        // B still holds the stale version
                        eventB.reserveTickets(1);

                        // Commit should fail due to optimistic locking
                    });

                    return null;

                } catch (RuntimeException e) {
                    return e;
                }
            });

            // Wait for Transaction A to commit successfully
            futureA.get(15, TimeUnit.SECONDS);

            // Transaction B should fail
            Throwable bFailure = futureB.get(15, TimeUnit.SECONDS);

            assertNotNull(
                    bFailure,
                    "Transaction B should fail with a version conflict"
            );

            assertTrue(
                    isOptimisticLockFailure(bFailure),
                    "Expected optimistic lock failure, got: " + bFailure
            );

            // Assert final committed database state
            Event reloadedEvent = eventRepository
                    .findById(createdEventId)
                    .orElseThrow();

            assertEquals(
                    2,
                    reloadedEvent.getAvailableTickets()
            );

            assertEquals(
                    Long.valueOf(initialVersion + 1),
                    reloadedEvent.getVersion()
            );

            System.out.println(
                    "B failed with optimistic lock conflict"
            );

            System.out.println(
                    "Final tickets: "
                            + reloadedEvent.getAvailableTickets()
            );

            System.out.println(
                    "Final version: " + reloadedEvent.getVersion()
            );

        } finally {
            // Release waiting threads if an assertion fails
            aHasRead.countDown();
            bHasRead.countDown();
            aFinished.countDown();

            executor.shutdownNow();

            assertTrue(
                    executor.awaitTermination(10, TimeUnit.SECONDS),
                    "Executor should terminate"
            );
        }
    }

    private static void await(CountDownLatch latch) {
        try {
            if (!latch.await(10, TimeUnit.SECONDS)) {
                throw new IllegalStateException(
                        "Timed out waiting for transaction"
                );
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(
                    "Transaction thread interrupted", e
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
