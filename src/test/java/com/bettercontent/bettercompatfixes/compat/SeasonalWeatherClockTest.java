package com.bettercontent.bettercompatfixes.compat;

import net.minecraft.world.level.storage.DimensionDataStorage;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import sereneseasons.season.SeasonSavedData;

import java.nio.file.Files;
import java.nio.file.Path;

import static com.bettercontent.bettercompatfixes.compat.SeasonalWeatherClock.useInitialSeason;
import static org.junit.jupiter.api.Assertions.*;

class SeasonalWeatherClockTest {
    @TempDir Path folder;

    @Test void repeatedWeatherReadsDoNotCreateACalendar() {
        DimensionDataStorage storage = new DimensionDataStorage(folder.toFile(), null);
        for (int tick = 0; tick < 10; tick++) assertTrue(useInitialSeason(storage, false, 1));
        storage.save();
        assertFalse(Files.exists(folder.resolve("seasons.dat")));
        assertNull(storage.get(SeasonSavedData::load, SeasonSavedData.DATA_IDENTIFIER));
    }

    @Test void realCalendarCreatedAfterReadTakesPrecedenceAndKeepsDirtyBit() {
        DimensionDataStorage storage = new DimensionDataStorage(folder.toFile(), null);
        assertTrue(useInitialSeason(storage, false, 1));
        SeasonSavedData calendar = storage.computeIfAbsent(SeasonSavedData::load, SeasonSavedData::new,
                SeasonSavedData.DATA_IDENTIFIER);
        assertFalse(useInitialSeason(storage, false, 1));
        assertFalse(calendar.isDirty());
        calendar.seasonCycleTicks = 12345;
        calendar.setDirty();
        assertFalse(useInitialSeason(storage, false, 1));
        assertSame(calendar, storage.get(SeasonSavedData::load, SeasonSavedData.DATA_IDENTIFIER));
        assertEquals(12345, calendar.seasonCycleTicks);
        assertTrue(calendar.isDirty());
    }

    @Test void activeRandomAndNonDefaultSeasonsAlwaysUseNativeProvider() {
        DimensionDataStorage storage = new DimensionDataStorage(folder.toFile(), null);
        assertFalse(useInitialSeason(storage, true, 1));
        for (int start = 0; start <= 12; start++) {
            if (start != 1) assertFalse(useInitialSeason(storage, false, start));
        }
    }
}
