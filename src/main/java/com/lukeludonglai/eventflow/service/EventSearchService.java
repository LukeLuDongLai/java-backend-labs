package com.lukeludonglai.eventflow.service;

import com.lukeludonglai.eventflow.domain.Event;
import com.lukeludonglai.eventflow.repository.EventRepository;
import com.lukeludonglai.eventflow.search.EventSearchCriteria;
import com.lukeludonglai.eventflow.search.EventSort;
import com.lukeludonglai.eventflow.search.EventSpecifications;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class EventSearchService {
    private final EventRepository eventRepository;

    public EventSearchService(EventRepository eventRepository){
        this.eventRepository = eventRepository;
    }

    public List<Event> search (EventSearchCriteria criteria){
        if (criteria == null){
            throw new IllegalArgumentException("Search criteria must not be null");
        }

        Specification<Event> spec = EventSpecifications.published();

        if (criteria.keyword() != null && !criteria.keyword().isBlank()){
            spec = spec.and(EventSpecifications.titleContains(criteria.keyword()));
        }

        if (criteria.category() != null){
            spec = spec.and(EventSpecifications.hasCategory(criteria.category()));
        }

        if (criteria.from() != null){
            spec = spec.and(EventSpecifications.startsFrom(criteria.from()));
        }

        if (criteria.to() != null){
            spec = spec.and(EventSpecifications.startsTo(criteria.to()));
        }

        if (criteria.maxPrice() != null){
            spec = spec.and(EventSpecifications.priceAtMost(criteria.maxPrice()));
        }

        return eventRepository.findAll(spec, getSort(criteria.sort()));
    }

    private Sort getSort(EventSort sort){
        if (sort == null){
            sort = EventSort.DATE_DESC;
        }
        return switch (sort) {
            case DATE_ASC -> Sort.by(
                    Sort.Order.asc("startsAt"),
                    Sort.Order.asc("title")
            );
            case DATE_DESC -> Sort.by(
                    Sort.Order.desc("startsAt"),
                    Sort.Order.asc("title")
            );
            case PRICE_ASC -> Sort.by(
                    Sort.Order.asc("unitPrice"),
                    Sort.Order.asc("title")
            );
            case PRICE_DESC -> Sort.by(
                    Sort.Order.desc("unitPrice"),
                    Sort.Order.asc("title")
            );
        };
    }

}
