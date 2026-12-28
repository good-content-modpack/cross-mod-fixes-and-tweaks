package com.goodcontent.crossmodfixes.learning;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

final class ControlEpisodeObservationTest {
    @Test void repeatedNativeDecisionCannotBecomeASecondPublication() {
        var decision = DistinctControlEpisode.advance("existing-token", "parcool:dodge", "parcool:dodge");
        assertEquals("unchanged", ControlEpisodeObservation.result(decision));
        assertEquals("repeated_action", ControlEpisodeObservation.reason(decision));
        assertFalse(ControlEpisodeObservation.reason(decision).contains("parcool:dodge"));
    }
    @Test void firstAndDistinctSecondUseDifferentPublishedCausesWithoutRawActions() {
        var first = DistinctControlEpisode.advance("", "", "parcool:dodge");
        var second = DistinctControlEpisode.advance("existing-token", "parcool:dodge", "parcool:vault");
        assertEquals("published", ControlEpisodeObservation.result(first));
        assertEquals("published", ControlEpisodeObservation.result(second));
        assertEquals("first_accepted", ControlEpisodeObservation.reason(first));
        assertEquals("distinct_second", ControlEpisodeObservation.reason(second));
    }
}
