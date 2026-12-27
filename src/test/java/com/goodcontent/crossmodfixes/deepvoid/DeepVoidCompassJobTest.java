package com.goodcontent.crossmodfixes.deepvoid;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;

final class DeepVoidCompassJobTest {
    @Test void threeColdSearchesRetainProgressPastTheOldCreationDeadline() {
        List<DeepVoidCompassSearch.Job> jobs = IntStream.range(0, 3).mapToObj(i -> new DeepVoidCompassSearch.Job(
                new BlockPos(i * 1024, -60, 0), IntStream.range(0, 289).mapToObj(x -> new ChunkPos(i * 1024 + x, 0)).toList())).toList();
        int tick = 0;
        for (int round = 0; round < 220; round++) {
            for (var job : jobs) {
                tick += 10;
                assertFalse(job.shouldRefresh(job.origin, tick), "Queued cold work must not be restarted at age 6000");
                job.next++;
            }
        }
        for (var job : jobs) {
            assertEquals(220, job.next);
            assertTrue(job.shouldRefresh(job.origin.east(32), tick));
            job.finished(tick);
            assertFalse(job.shouldRefresh(job.origin, tick + 5999));
            assertTrue(job.shouldRefresh(job.origin, tick + 6000));
        }
    }
}
