package com.goodcontent.crossmodfixes.compat.epicfight;

import java.util.WeakHashMap;

/** Coalesces in-flight actions and bounds snapshot refreshes per live connection. */
final class StyleActionGate<K> {
    private static final long REFRESH_INTERVAL = 250_000_000L;
    private static final class Slot {
        boolean refreshing, selecting, refreshed;
        long lastRefresh;
    }
    private final WeakHashMap<K, Slot> slots = new WeakHashMap<>();

    synchronized boolean begin(K connection, boolean refresh, long now) {
        if (connection == null) return false;
        var slot = slots.computeIfAbsent(connection, ignored -> new Slot());
        if (refresh) {
            if (slot.refreshing || (slot.refreshed && now - slot.lastRefresh < REFRESH_INTERVAL)) return false;
            slot.refreshing = slot.refreshed = true;
            slot.lastRefresh = now;
        } else {
            if (slot.selecting) return false;
            slot.selecting = true;
        }
        return true;
    }

    synchronized void finish(K connection, boolean refresh) {
        var slot = slots.get(connection);
        if (slot == null) return;
        if (refresh) slot.refreshing = false;
        else slot.selecting = false;
    }
}
