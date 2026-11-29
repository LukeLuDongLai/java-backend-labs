package com.lukeludonglai.eventflow.search;

import com.lukeludonglai.eventflow.domain.Event;
import com.lukeludonglai.eventflow.domain.EventCategory;
import com.lukeludonglai.eventflow.domain.EventStatus;
import org.springframework.data.jpa.domain.Specification;

import java.math.BigDecimal;
import java.time.ZonedDateTime;
import java.util.Locale;

public final class EventSpecifications {

    private EventSpecifications() {
    }

    public static Specification<Event> published() {
        return (root, query, cb) ->
                cb.equal(root.get("status"), EventStatus.PUBLISHED);
    }

    public static Specification<Event> titleContains(String keyword) {
        String normalized = keyword.strip().toLowerCase(Locale.ROOT);
        String pattern = "%" + escapeLike(normalized) + "%";

        return ((root, query, cb) ->
                cb.like(
                        cb.lower(root.get("title")),
                        pattern,
                        '\\'
                ));
    }

    public static Specification<Event> hasCategory(EventCategory category) {
        return ((root, query, criteriaBuilder) ->
                criteriaBuilder.equal(root.get("category"), category));
    }

    public static Specification<Event> startsFrom(ZonedDateTime from) {
        return ((root, query, criteriaBuilder) ->
                criteriaBuilder.greaterThanOrEqualTo(
                        root.<ZonedDateTime>get("startsAt"),
                        from
                )
        );
    }

    public static Specification<Event> startsTo(ZonedDateTime to) {
        return ((root, query, criteriaBuilder) ->
                criteriaBuilder.lessThanOrEqualTo(
                        root.<ZonedDateTime>get("startsAt"),
                        to
                )
        );
    }

    public static Specification<Event> priceAtMost(BigDecimal maxPrice) {
        return ((root, query, criteriaBuilder) ->
                criteriaBuilder.lessThanOrEqualTo(
                        root.<BigDecimal>get("unitPrice"),
                        maxPrice
                )
        );
    }

    private static String escapeLike(String value) {
        return value.replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_");
    }
}