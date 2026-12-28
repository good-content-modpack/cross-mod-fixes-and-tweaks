package com.goodcontent.crossmodfixes.learning;

import java.util.Objects;
import java.util.Set;

/** Pure transition policy for a two-distinct-control learning episode. */
final class DistinctControlEpisode {
    // Exact canonical IDs. Never trim or reinterpret malformed persisted controls.
    private static final Set<String> QUALIFYING_ACTIONS = Set.of(
            "parcool:dodge", "parcool:fast_run", "parcool:hang_on", "parcool:vault",
            "parcool:ride_zipline", "parcool:hang_down", "parcool:slide_down");

    static boolean qualifies(String action) { return action != null && QUALIFYING_ACTIONS.contains(action); }
    private DistinctControlEpisode() {
    }

    static Transition advance(final String token, final String firstAction, final String currentAction) {
        Objects.requireNonNull(currentAction, "currentAction");
        if (!validToken(token) || !qualifies(firstAction)) {
            return Transition.FIRST;
        }
        return firstAction.equals(currentAction) ? Transition.REPEAT : Transition.DISTINCT_SECOND;
    }

    private static boolean validToken(final String token) {
        if (token == null || token.isBlank() || token.length() > 128) {
            return false;
        }
        for (int index = 0; index < token.length(); index++) {
            final char character = token.charAt(index);
            if (character < 0x21 || character > 0x7e) {
                return false;
            }
        }
        return true;
    }

    enum Transition {
        FIRST,
        REPEAT,
        DISTINCT_SECOND
    }
}
