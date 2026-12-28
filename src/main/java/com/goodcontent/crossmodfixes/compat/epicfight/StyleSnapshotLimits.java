package com.goodcontent.crossmodfixes.compat.epicfight;

import net.minecraft.resources.ResourceLocation;

import java.util.Collection;
import java.util.List;

/** Display-only projection. Never trim the authoritative catalogue or player NBT. */
final class StyleSnapshotLimits {
    static final int MAX_ROWS = 4_096;
    static final int MAX_SOURCES = 512;
    static final int MAX_MOTIONS = 4_096;
    static final int MAX_ID = 64;
    static final int MAX_NAME = 120;
    // Leave ample space for Forge/vanilla packet framing below the 1 MiB custom payload cap.
    static final int BODY_BUDGET = 768 * 1024;

    private StyleSnapshotLimits() {}

    static List<ResourceLocation> sources(Collection<ResourceLocation> sources) {
        return sources.stream().filter(StyleSnapshotPages::encodable).sorted().limit(MAX_SOURCES).toList();
    }

    static String name(String name) {
        if (name.length() <= MAX_NAME) return name;
        int length = MAX_NAME;
        if (Character.isHighSurrogate(name.charAt(length - 1))) length--;
        return name.substring(0, length);
    }

    static long utfBytes(String string) { return 5 + 4L * string.length(); }

    static long idBytes(ResourceLocation id) {
        return 5 + 4L * (id.getNamespace().length() + 1L + id.getPath().length());
    }

    record RowBudget(String name, List<ResourceLocation> sources, List<StyleProgress> progress, long bytes) {}

    static RowBudget fitRow(String id, String label, Collection<ResourceLocation> allSources,
                            List<StyleProgress> allProgress, long available) {
        String name = name(label);
        long bytes = utfBytes(id) + utfBytes(name) + 11; // two counts and learned flag
        if (bytes > available) return null;
        int attacks = (int) Math.min(Math.min(allProgress.size(), MAX_MOTIONS), (available - bytes) / 6);
        bytes += 6L * attacks;
        var sources = sources(allSources);
        int count = 0;
        for (var source : sources) {
            long next = idBytes(source);
            if (bytes + next > available) break;
            bytes += next;
            count++;
        }
        return new RowBudget(name, List.copyOf(sources.subList(0, count)),
                List.copyOf(allProgress.subList(0, attacks)), bytes);
    }
}
