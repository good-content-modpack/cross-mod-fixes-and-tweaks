package com.goodcontent.crossmodfixes.compat;

/** Queued chunk packets are only valid for the original player instance in the original level. */
public final class QueuedChunkDelivery {
    private QueuedChunkDelivery() {}

    public static <P, L> boolean matches(P captured, P current, L playerLevel, L chunkLevel) {
        return captured != null && captured == current && playerLevel == chunkLevel;
    }
}
