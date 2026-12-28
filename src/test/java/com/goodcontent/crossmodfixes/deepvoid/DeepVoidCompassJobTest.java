package com.goodcontent.crossmodfixes.deepvoid;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;

final class DeepVoidCompassJobTest {
    @Test void expiredNativeRequestCannotPublishOrReleaseItsReplacement() {
        var window = new CompassRequestWindow<String>();
        var old = window.begin("never completed", 100);
        assertNull(window.expire(299));
        assertSame(old, window.expire(300));
        var newer = window.begin("replacement", 300);
        assertFalse(window.complete(old));
        assertFalse(window.canStart());
        assertTrue(window.complete(newer));
        assertTrue(window.canStart());
    }

    @Test void indefinitelyStalledNativeWorkCannotAccumulateWithoutBound() {
        var window = new CompassRequestWindow<Integer>();
        var first = window.begin(0, 0);
        assertSame(first, window.expire(200));
        var second = window.begin(1, 200);
        assertSame(second, window.expire(400));
        assertFalse(window.canStart());
        assertFalse(window.complete(first));
        assertTrue(window.canStart());
    }

    @Test void transientFailureRetriesTheSameNearestCandidateAndTeleportInvalidatesIt() {
        var job = new DeepVoidCompassSearch.Job(null, BlockPos.ZERO, List.of(new ChunkPos(0, 0), new ChunkPos(1, 0)));
        assertTrue(job.ready(100));
        var first = job.candidates.get(job.next++);
        job.retry(100);
        assertFalse(job.ready(119));
        assertFalse(job.nearby(BlockPos.ZERO.east(40)));
        assertTrue(job.ready(120));
        assertEquals(first, job.candidates.get(job.next++));
        job.finished(120);
        assertFalse(job.ready(121));
    }
    @Test void threeColdSearchesRetainProgressPastTheOldCreationDeadline() {
        List<DeepVoidCompassSearch.Job> jobs = IntStream.range(0, 3).mapToObj(i -> new DeepVoidCompassSearch.Job(
                null, new BlockPos(i * 1024, -60, 0), IntStream.range(0, 289).mapToObj(x -> new ChunkPos(i * 1024 + x, 0)).toList())).toList();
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
