package com.pseudoclient.onboarding.decision;

import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

@Component
public class DecisionConcurrencyGuard {

    private final Map<String, AtomicBoolean> locks = new ConcurrentHashMap<>();

    public boolean tryAcquire(String applicationReference) {
        return locks.computeIfAbsent(applicationReference, key -> new AtomicBoolean(false))
                .compareAndSet(false, true);
    }

    public void release(String applicationReference) {
        AtomicBoolean lock = locks.get(applicationReference);
        if (lock != null) {
            lock.set(false);
        }
    }

    public boolean isLocked(String applicationReference) {
        AtomicBoolean lock = locks.get(applicationReference);
        return lock != null && lock.get();
    }
}
