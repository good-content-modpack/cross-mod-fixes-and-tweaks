package com.goodcontent.crossmodfixes.compat;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

final class QueuedChunkDeliveryTest {
    @Test void replacedRecipientCannotReceiveAChunkEvenIfItsOldLevelStillMatches() {
        record Player(int uuid) {}
        var before = new Player(1);
        var after = new Player(1);
        var overworld = new Object();
        var destination = new Object();
        assertEquals(before, after);
        assertFalse(QueuedChunkDelivery.matches(before, after, overworld, overworld));
        assertFalse(QueuedChunkDelivery.matches(after, after, destination, overworld));
        assertFalse(QueuedChunkDelivery.matches(before, null, overworld, overworld));
        assertTrue(QueuedChunkDelivery.matches(after, after, destination, destination));
    }
}
