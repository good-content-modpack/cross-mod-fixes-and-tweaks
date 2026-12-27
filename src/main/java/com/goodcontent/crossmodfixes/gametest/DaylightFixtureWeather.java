package com.goodcontent.crossmodfixes.gametest;

import net.minecraft.world.level.storage.ServerLevelData;

/** Temporary daylight scene state; each weather timer is saved and restored independently. */
final class DaylightFixtureWeather implements AutoCloseable {
    private record Weather(long dayTime, int clear, int rain, int thunder, boolean raining, boolean thundering) {
        static Weather read(ServerLevelData data) {
            return new Weather(data.getDayTime(), data.getClearWeatherTime(), data.getRainTime(), data.getThunderTime(),
                    data.isRaining(), data.isThundering());
        }

        void apply(ServerLevelData data) {
            data.setDayTime(dayTime);
            data.setClearWeatherTime(clear);
            data.setRainTime(rain);
            data.setThunderTime(thunder);
            data.setRaining(raining);
            data.setThundering(thundering);
        }
    }

    private final ServerLevelData data;
    private final Weather prior;
    private boolean closed;

    DaylightFixtureWeather(ServerLevelData data, long dayTime) {
        this.data = data;
        prior = Weather.read(data);
        try {
            new Weather(dayTime, 0, 0, 0, false, false).apply(data);
        } catch (RuntimeException failure) {
            try { close(); } catch (RuntimeException restoration) { failure.addSuppressed(restoration); }
            throw failure;
        }
    }

    @Override public void close() {
        if (closed) return;
        prior.apply(data);
        closed = true;
    }
}
