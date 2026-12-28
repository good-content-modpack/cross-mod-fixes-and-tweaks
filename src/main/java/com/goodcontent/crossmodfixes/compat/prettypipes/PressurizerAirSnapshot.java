package com.goodcontent.crossmodfixes.compat.prettypipes;

/** A menu owns one air snapshot. Vanilla sends changed data slots in registration order. */
public final class PressurizerAirSnapshot {
    private int sampled, revision;
    private int pendingLow, pendingHigh, received, receivedRevision;

    /** The first slot samples the server's signed value for all three reads. */
    public int sampleLow(int air) {
        if (sampled != air) {
            sampled = air;
            revision = (revision + 1) & 0xffff;
        }
        return PressurizerAirPolicy.low(sampled);
    }

    public int sampledHigh() { return PressurizerAirPolicy.high(sampled); }
    public int revision() { return revision; }
    public int receivedRevision() { return receivedRevision; }
    public int received() { return received; }

    public void receiveLow(int value) { pendingLow = value & 0xffff; }
    public void receiveHigh(int value) { pendingHigh = value & 0xffff; }
    public void commit(int value) {
        received = PressurizerAirPolicy.combine(pendingLow, pendingHigh);
        receivedRevision = value & 0xffff;
    }
}
