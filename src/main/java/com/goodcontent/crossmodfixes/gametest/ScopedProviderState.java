package com.goodcontent.crossmodfixes.gametest;

import java.util.Map;

/** A synchronous, owned fixture borrows one provider slot and never adopts another owner. */
final class ScopedProviderState {
    private ScopedProviderState() {}

    static <K, V> void run(Map<K, V> state, K key, V original, V isolated, Runnable action) {
        if (!state.replace(key, original, isolated)) throw new IllegalStateException("Provider fixture slot changed before admission");
        try {
            action.run();
        } finally {
            if (!state.replace(key, isolated, original)) throw new IllegalStateException("Provider fixture slot changed before restoration");
        }
    }
}
