package com.pseudoclient.onboarding.decision;

import org.springframework.stereotype.Component;

import java.time.Year;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

@Component
public class CorporateCustomerIdGenerator {

    private final Map<Integer, AtomicLong> yearSequences = new ConcurrentHashMap<>();

    public String next() {
        int year = Year.now().getValue();
        long next = yearSequences.computeIfAbsent(year, key -> new AtomicLong(0)).incrementAndGet();
        return String.format(Locale.ROOT, "PC-CUST-%d-%06d", year, next);
    }
}
