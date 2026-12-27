package com.goodcontent.crossmodfixes.compat;

import java.util.List;

public final class HyleSecondaryStone {
    private HyleSecondaryStone() {}

    /** Hyle maps [-1, 1] to [0, count]. The upper endpoint belongs to the last stratum. */
    public static <T> T select(List<T> stones, int index) {
        return stones.get(Math.max(0, Math.min(index, stones.size() - 1)));
    }
}
