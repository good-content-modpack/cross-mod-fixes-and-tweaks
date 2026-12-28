package com.goodcontent.crossmodfixes.compat.prettypipes;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class PressurizerAirSnapshotTest {
    @Test void aClientFrameBetweenWordsNeverDisplaysAnImpossiblePressure() {
        var server = new PressurizerAirSnapshot();
        var client = new PressurizerAirSnapshot();
        client.receiveLow((short) server.sampleLow(-1));
        assertEquals(0, client.received());
        client.receiveHigh((short) server.sampledHigh());
        assertEquals(0, client.received());
        client.commit(server.revision());
        assertEquals(-1, client.received());
        client.receiveLow((short) server.sampleLow(-2)); // High word unchanged, so no packet.
        assertEquals(-1, client.received());
        client.commit(server.revision());
        assertEquals(-2, client.received());
    }

    @Test void fullSignedValuesSurviveRevisionWrapWithoutNewTokens() {
        var server = new PressurizerAirSnapshot();
        for (int n = 1; n <= 65535; n++) server.sampleLow(n);
        assertEquals(65535, server.revision());
        var client = new PressurizerAirSnapshot();
        client.receiveLow(server.sampleLow(Integer.MIN_VALUE));
        client.receiveHigh(server.sampledHigh());
        assertEquals(0, server.revision());
        client.commit(server.revision());
        assertEquals(Integer.MIN_VALUE, client.received());
        server.sampleLow(Integer.MIN_VALUE);
        assertEquals(0, server.revision(), "Same sample does not emit another commit");
    }
}
