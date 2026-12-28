package com.goodcontent.crossmodfixes.deepvoid;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;

/** Server-thread ownership for native lookups which cannot be safely cancelled. */
final class CompassRequestWindow<T> {
    static final int TIMEOUT_TICKS = 200;
    private static final int MAX_ABANDONED = 2;
    record Request<T>(T work, int startedAt) {}
    private final Set<Request<T>> abandoned = Collections.newSetFromMap(new IdentityHashMap<>());
    private Request<T> active;

    boolean canStart() { return active == null && abandoned.size() < MAX_ABANDONED; }

    Request<T> begin(T work, int now) {
        if (!canStart()) throw new IllegalStateException("Compass request budget exhausted");
        return active = new Request<>(work, now);
    }

    Request<T> expire(int now) {
        if (active == null || now - active.startedAt() < TIMEOUT_TICKS) return null;
        var expired = active;
        abandoned.add(expired);
        active = null;
        return expired;
    }

    boolean complete(Request<T> request) {
        if (active == request) {
            active = null;
            return true;
        }
        abandoned.remove(request);
        return false;
    }
}
