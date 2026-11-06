package com.lukeludonglai.eventflow;
import java.time.Clock;

import com.lukeludonglai.eventflow.database.JpaEntityManagerFactory;
import com.lukeludonglai.eventflow.persistence.BookingPersistence;
import com.lukeludonglai.eventflow.persistence.hibernate.HibernateBookingPersistence;
import com.lukeludonglai.eventflow.pricing.PricingPolicy;
import com.lukeludonglai.eventflow.pricing.StandardPricingPolicy;
import com.lukeludonglai.eventflow.repository.BookingRepository;
import com.lukeludonglai.eventflow.repository.EventRepository;
import com.lukeludonglai.eventflow.repository.hibernate.HibernateBookingRepository;
import com.lukeludonglai.eventflow.repository.hibernate.HibernateEventRepository;
import jakarta.persistence.EntityManagerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;

@Configuration
@ComponentScan
public class AppConfig {

    @Bean(destroyMethod = "close")
    public EntityManagerFactory entityManagerFactory() {
        return JpaEntityManagerFactory.create();
    }

    @Bean
    public Clock clock() {
        return Clock.systemUTC();
    }

}
