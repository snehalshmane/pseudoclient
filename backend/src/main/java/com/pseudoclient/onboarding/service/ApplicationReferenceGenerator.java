package com.pseudoclient.onboarding.service;

import org.springframework.stereotype.Component;

import java.time.Year;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Issues unique application references in the format PC-EU-YYYY-NNNNNN.
 */
@Component
public class ApplicationReferenceGenerator {

    private final AtomicLong sequence = new AtomicLong(0);

    public String next() {
        int year = Year.now().getValue();
        long next = sequence.incrementAndGet();
        return String.format("PC-EU-%d-%06d", year, next);
    }
}
