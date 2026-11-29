
package com.lukeludonglai.eventflow.integration;

import com.lukeludonglai.eventflow.domain.Event;
import com.lukeludonglai.eventflow.domain.EventCategory;
import com.lukeludonglai.eventflow.repository.EventRepository;
import com.lukeludonglai.eventflow.search.EventSearchCriteria;
import com.lukeludonglai.eventflow.search.EventSort;
import com.lukeludonglai.eventflow.service.EventSearchService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class EventSearchServiceIntegrationTest {

    @Autowired
    private EventRepository eventRepository;

    @Autowired
    private EventSearchService searchService;

    private Event javaMeetup;
    private Event springConference;
    private Event musicFestival;

    @BeforeEach
    void setUp() {
        javaMeetup = createAndSavePublishedEvent(
                "Barcelona Java Meetup",
                EventCategory.TECH,
                date(2030, 9, 10),
                "20.00"
        );

        springConference = createAndSavePublishedEvent(
                "Spring Barcelona Conference",
                EventCategory.TECH,
                date(2030, 9, 20),
                "35.00"
        );

        musicFestival = createAndSavePublishedEvent(
                "Barcelona Music Festival",
                EventCategory.MUSIC,
                date(2030, 9, 15),
                "50.00"
        );
    }

    // ==================== STATUS ====================

    @Test
    void shouldReturnPublishedEvents() {
        List<Event> result = searchService.search(emptyCriteria());

        assertEquals(3, result.size());
        assertTrue(ids(result).contains(javaMeetup.getId()));
        assertTrue(ids(result).contains(springConference.getId()));
        assertTrue(ids(result).contains(musicFestival.getId()));
    }

    @Test
    void shouldExcludeDraftEvents() {
        Event draftEvent = createEvent(
                "Draft Java Event",
                EventCategory.TECH,
                date(2030, 9, 25),
                "10.00"
        );

        draftEvent = eventRepository.saveAndFlush(draftEvent);

        List<Event> result = searchService.search(emptyCriteria());

        assertEquals(3, result.size());
        assertFalse(ids(result).contains(draftEvent.getId()));
    }

    // ==================== KEYWORD ====================

    @Test
    void shouldSearchTitleByPartialKeywordIgnoringCase() {
        EventSearchCriteria criteria = new EventSearchCriteria(
                "JAVA",
                null,
                null,
                null,
                null,
                EventSort.DATE_ASC
        );

        List<Event> result = searchService.search(criteria);

        assertEquals(1, result.size());
        assertEquals(javaMeetup.getId(), result.get(0).getId());
    }

    @Test
    void shouldTreatLikeWildcardsAsLiteralCharacters() {
        Event matchingEvent = createAndSavePublishedEvent(
                "100% Java_ Meetup",
                EventCategory.TECH,
                date(2030, 9, 30),
                "15.00"
        );

        // Would match incorrectly if % and _ were not escaped.
        createAndSavePublishedEvent(
                "100 Amazing JavaX Meetup",
                EventCategory.TECH,
                date(2030, 9, 29),
                "15.00"
        );

        EventSearchCriteria criteria = new EventSearchCriteria(
                "100% Java_",
                null,
                null,
                null,
                null,
                EventSort.DATE_ASC
        );

        List<Event> result = searchService.search(criteria);

        assertEquals(1, result.size());
        assertEquals(matchingEvent.getId(), result.get(0).getId());
    }

    // ==================== CATEGORY ====================

    @Test
    void shouldFilterByCategory() {
        EventSearchCriteria criteria = new EventSearchCriteria(
                null,
                EventCategory.TECH,
                null,
                null,
                null,
                EventSort.DATE_ASC
        );

        List<Event> result = searchService.search(criteria);

        assertEquals(2, result.size());
        assertTrue(ids(result).contains(javaMeetup.getId()));
        assertTrue(ids(result).contains(springConference.getId()));
        assertFalse(ids(result).contains(musicFestival.getId()));
    }

    // ==================== DATE RANGE ====================

    @Test
    void shouldIncludeEventOnFromBoundary() {
        EventSearchCriteria criteria = new EventSearchCriteria(
                null,
                null,
                javaMeetup.getStartsAt(),
                null,
                null,
                EventSort.DATE_ASC
        );

        List<Event> result = searchService.search(criteria);

        assertTrue(ids(result).contains(javaMeetup.getId()));
    }

    @Test
    void shouldExcludeEventBeforeFromBoundary() {
        EventSearchCriteria criteria = new EventSearchCriteria(
                null,
                null,
                date(2030, 9, 15),
                null,
                null,
                EventSort.DATE_ASC
        );

        List<Event> result = searchService.search(criteria);

        assertEquals(2, result.size());
        assertFalse(ids(result).contains(javaMeetup.getId()));
        assertTrue(ids(result).contains(musicFestival.getId()));
        assertTrue(ids(result).contains(springConference.getId()));
    }

    @Test
    void shouldIncludeEventOnToBoundary() {
        EventSearchCriteria criteria = new EventSearchCriteria(
                null,
                null,
                null,
                javaMeetup.getStartsAt(),
                null,
                EventSort.DATE_ASC
        );

        List<Event> result = searchService.search(criteria);

        assertEquals(1, result.size());
        assertEquals(javaMeetup.getId(), result.get(0).getId());
    }

    // ==================== PRICE ====================

    @Test
    void shouldFilterEventsAboveMaximumPrice() {
        EventSearchCriteria criteria = new EventSearchCriteria(
                null,
                null,
                null,
                null,
                new BigDecimal("35.00"),
                EventSort.DATE_ASC
        );

        List<Event> result = searchService.search(criteria);

        assertEquals(2, result.size());
        assertTrue(ids(result).contains(javaMeetup.getId()));

        // Exactly 35.00 must still be included.
        assertTrue(ids(result).contains(springConference.getId()));

        assertFalse(ids(result).contains(musicFestival.getId()));
    }

    // ==================== SORTING ====================

    @Test
    void shouldSortEventsByDateAscending() {
        EventSearchCriteria criteria = new EventSearchCriteria(
                null, null, null, null, null,
                EventSort.DATE_ASC
        );

        List<Event> result = searchService.search(criteria);

        assertEquals(
                List.of(
                        javaMeetup.getId(),
                        musicFestival.getId(),
                        springConference.getId()
                ),
                ids(result)
        );
    }

    @Test
    void shouldSortEventsByDateDescending() {
        EventSearchCriteria criteria = new EventSearchCriteria(
                null, null, null, null, null,
                EventSort.DATE_DESC
        );

        List<Event> result = searchService.search(criteria);

        assertEquals(
                List.of(
                        springConference.getId(),
                        musicFestival.getId(),
                        javaMeetup.getId()
                ),
                ids(result)
        );
    }

    @Test
    void shouldSortEventsByPriceAscending() {
        EventSearchCriteria criteria = new EventSearchCriteria(
                null, null, null, null, null,
                EventSort.PRICE_ASC
        );

        List<Event> result = searchService.search(criteria);

        assertEquals(
                List.of(
                        javaMeetup.getId(),
                        springConference.getId(),
                        musicFestival.getId()
                ),
                ids(result)
        );
    }

    @Test
    void shouldSortEventsByPriceDescending() {
        EventSearchCriteria criteria = new EventSearchCriteria(
                null, null, null, null, null,
                EventSort.PRICE_DESC
        );

        List<Event> result = searchService.search(criteria);

        assertEquals(
                List.of(
                        musicFestival.getId(),
                        springConference.getId(),
                        javaMeetup.getId()
                ),
                ids(result)
        );
    }

    // ==================== COMBINED FILTERS ====================

    @Test
    void shouldCombineMultipleSearchFilters() {
        EventSearchCriteria criteria = new EventSearchCriteria(
                "java",
                EventCategory.TECH,
                null,
                null,
                new BigDecimal("30.00"),
                EventSort.PRICE_ASC
        );

        List<Event> result = searchService.search(criteria);

        assertEquals(1, result.size());
        assertEquals(javaMeetup.getId(), result.get(0).getId());
    }

    // ==================== EMPTY RESULTS ====================

    @Test
    void shouldReturnEmptyListWhenNothingMatches() {
        EventSearchCriteria criteria = new EventSearchCriteria(
                "python",
                null,
                null,
                null,
                null,
                EventSort.DATE_ASC
        );

        List<Event> result = searchService.search(criteria);

        assertNotNull(result);
        assertTrue(result.isEmpty());
    }

    // ==================== VALIDATION ====================

    @Test
    void shouldRejectNullCriteria() {
        assertThrows(
                IllegalArgumentException.class,
                () -> searchService.search(null)
        );
    }

    // ==================== TEST HELPERS ====================

    private Event createAndSavePublishedEvent(
            String title,
            EventCategory category,
            ZonedDateTime startsAt,
            String price
    ) {
        Event event = createEvent(title, category, startsAt, price);

        event.publish();

        return eventRepository.saveAndFlush(event);
    }

    private Event createEvent(
            String title,
            EventCategory category,
            ZonedDateTime startsAt,
            String price
    ) {
        return new Event(
                title,
                category,
                startsAt,
                new BigDecimal(price),
                100
        );
    }

    private EventSearchCriteria emptyCriteria() {
        return new EventSearchCriteria(
                null,
                null,
                null,
                null,
                null,
                EventSort.DATE_ASC
        );
    }

    private List<UUID> ids(List<Event> events) {
        return events.stream()
                .map(Event::getId)
                .toList();
    }

    private ZonedDateTime date(
            int year,
            int month,
            int day
    ) {
        return ZonedDateTime.of(
                year,
                month,
                day,
                18,
                0,
                0,
                0,
                ZoneId.of("Europe/Madrid")
        );
    }
}
