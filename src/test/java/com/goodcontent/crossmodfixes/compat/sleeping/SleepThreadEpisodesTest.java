package com.goodcontent.crossmodfixes.compat.sleeping;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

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
    void reusesOneValidEpisodeToken() {
        assertEquals("persisted", SleepThreadEpisodes.episodeToken(true, "persisted", "generated"));
        assertEquals("generated", SleepThreadEpisodes.episodeToken(false, "persisted", "generated"));
        assertEquals("generated", SleepThreadEpisodes.episodeToken(true, "", "generated"));
        assertFalse(SleepThreadEpisodes.canResume(true, ""));
        assertFalse(SleepThreadEpisodes.canResume(true, "bad\nvalue"));
        assertTrue(SleepThreadEpisodes.canResume(true, "persisted"));
    }
}
