package com.bettercontent.bettercompatfixes.compat;

import net.minecraft.world.level.storage.DimensionDataStorage;
import sereneseasons.season.SeasonSavedData;

/** Serene Seasons 9.1.0.3 starts a fixed early-spring calendar at tick zero. */
public final class SeasonalWeatherClock {
    private SeasonalWeatherClock() {}

    public static boolean useInitialSeason(DimensionDataStorage storage, boolean whitelisted, int startingSubSeason) {
        // get loads existing state and caches misses without creating a dirty calendar.
        // An explicit season change can still computeIfAbsent and save it normally.
        return !whitelisted && startingSubSeason == 1
                && storage.get(SeasonSavedData::load, SeasonSavedData.DATA_IDENTIFIER) == null;
    }
}
