package com.goodcontent.crossmodfixes.compat;

import java.util.function.IntFunction;

/** Sample valid replacements by distance with a stable shallower/upper tie-breaker. */
public final class NearestStratum {
    private NearestStratum() {}

    public static <T> T select(int size, int position, IntFunction<T> usable) {
        if (size <= 0) return null;
        int center = Math.max(0, Math.min(position, size - 1));
        for (int distance = 0; distance < size; distance++) {
            if (distance < size - center) {
                T above = usable.apply(center + distance);
                if (above != null) return above;
            }
            if (distance > 0 && distance <= center) {
                T below = usable.apply(center - distance);
                if (below != null) return below;
            }
        }
        return null;
    }
}
