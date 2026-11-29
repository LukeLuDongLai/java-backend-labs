package com.lukeludonglai.eventflow.service;

import java.time.Clock;
import java.time.Instant;
import org.springframework.stereotype.Service;

@Service
public class EventTimeService {
    private final Clock clock;

    public EventTimeService(Clock clock) {
        this.clock = clock;
    }

    public boolean isUpcoming(Instant eventTime) {
        return eventTime.isAfter(Instant.now(clock));
    }
}
