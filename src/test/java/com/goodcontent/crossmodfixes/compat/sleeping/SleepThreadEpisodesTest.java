package com.goodcontent.crossmodfixes.compat.sleeping;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import java.util.List;

import org.junit.jupiter.api.Test;

final class SleepThreadEpisodesTest {
    @Test
    void detectsOnlyTimelapseBoundaries() {
        assertEquals(SleepThreadEpisodes.Transition.START, SleepThreadEpisodes.transition(false, true));
        assertEquals(SleepThreadEpisodes.Transition.FINISH, SleepThreadEpisodes.transition(true, false));
        assertEquals(SleepThreadEpisodes.Transition.NONE, SleepThreadEpisodes.transition(false, false));
        assertEquals(SleepThreadEpisodes.Transition.NONE, SleepThreadEpisodes.transition(true, true));
    }

    @Test
    void consecutiveNightsRetainOnlyExactParticipantsAndInterruptionIsNotSuccessAtDawn() {
        // Same account, different player object after reconnect; membership is by entity instance.
        record Identity(String account) {}
        var first = new Identity("player-one");
        var reconnect = new Identity("player-one");
        var second = new Identity("player-two");
        var tracker = new TimelapseParticipants<Identity>();
        var a = tracker.begin(List.of(first, second), player -> player == first);
        assertTrue(tracker.includes(first));
        assertFalse(tracker.includes(reconnect));
        assertFalse(a.contains(second));
        tracker.interrupt();
        assertFalse(tracker.end(true).successful());
        assertFalse(tracker.includes(first));
        var b = tracker.begin(List.of(reconnect, second), player -> player == second);
        assertNotEquals(a.id(), b.id());
        assertFalse(b.contains(reconnect));
        assertTrue(b.contains(second));
        assertTrue(tracker.end(true).successful());
        assertFalse(tracker.active());
    }

    @Test
    void reusesOneValidEpisodeToken() {
        assertEquals("persisted", SleepThreadEpisodes.episodeToken(true, "persisted", "generated"));
        assertEquals("generated", SleepThreadEpisodes.episodeToken(false, "persisted", "generated"));
        assertEquals("generated", SleepThreadEpisodes.episodeToken(true, "", "generated"));
        assertFalse(SleepThreadEpisodes.canResume(true, ""));
        assertFalse(SleepThreadEpisodes.canResume(true, "bad\nvalue"));
        assertTrue(SleepThreadEpisodes.canResume(true, "persisted"));
    }
}
