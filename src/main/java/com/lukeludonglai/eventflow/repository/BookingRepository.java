package com.lukeludonglai.eventflow.repository;

import com.lukeludonglai.eventflow.domain.Booking;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface BookingRepository
        extends JpaRepository<Booking, UUID> {
}
