package com.goodcontent.crossmodfixes.learning;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import java.util.UUID;

import org.junit.jupiter.api.Test;

final class DistinctControlEpisodeTest {
    @Test void staleOrNoncanonicalSavedActionCannotCompleteAnEpisode() {
        for (String previous : new String[]{"parcool:unknown", "parcool:dodge\n", "ParCool:dodge", "dodge"}) {
            assertEquals(DistinctControlEpisode.Transition.FIRST,
                    DistinctControlEpisode.advance("valid-episode", previous, "parcool:vault"));
        }
    }
    @Test
    void consecutiveOpeningsForSamePlayerNeedNoTickAdvanceToDiffer() {
        var player = new UUID(0, 1);
        var first = CustomControlEpisodes.openingToken(player);
        var next = CustomControlEpisodes.openingToken(player);
        assertNotEquals(first, next);
        assertEquals(DistinctControlEpisode.Transition.DISTINCT_SECOND,
                DistinctControlEpisode.advance(first, "parcool:dodge", "parcool:vault"));
        assertEquals(DistinctControlEpisode.Transition.DISTINCT_SECOND,
                DistinctControlEpisode.advance(next, "parcool:dodge", "parcool:vault"));
    }

    @Test
    void startsWhenNoPersistedEpisodeExists() {
        assertEquals(
                DistinctControlEpisode.Transition.FIRST,
                DistinctControlEpisode.advance("", "", "parcool:dodge"));
    }

    @Test
    void restartsWhenPersistedCorrelationIsMalformed() {
        assertEquals(
                DistinctControlEpisode.Transition.FIRST,
                DistinctControlEpisode.advance("not printable\n", "parcool:dodge", "parcool:vault"));
        assertEquals(
                DistinctControlEpisode.Transition.FIRST,
                DistinctControlEpisode.advance("x".repeat(129), "parcool:dodge", "parcool:vault"));
    }

    @Test
    void repeatingTheFirstActionDoesNotComplete() {
        assertEquals(
                DistinctControlEpisode.Transition.REPEAT,
                DistinctControlEpisode.advance("episode-1", "parcool:dodge", "parcool:dodge"));
    }

    @Test
    void aDifferentActionCompletesTheEpisode() {
        assertEquals(
                DistinctControlEpisode.Transition.DISTINCT_SECOND,
                DistinctControlEpisode.advance("episode-1", "parcool:dodge", "parcool:vault"));
    }
}
