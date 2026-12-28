package com.goodcontent.crossmodfixes.learning;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

final class ParCoolControlLearningResourceTest {
    private static final Path SOURCE_ROOT = Path.of(
            "src/main/java/com/goodcontent/crossmodfixes");

    @Test
    void usesTheAuthoritativeServerStartBoundaryAndPersistentEpisode() throws IOException {
        final String source = Files.readString(SOURCE_ROOT.resolve("learning/ParCoolControlLearning.java"));
        final String episodes = Files.readString(SOURCE_ROOT.resolve("learning/CustomControlEpisodes.java"));
        assertTrue(source.contains("com.alrex.parcool.api.action.ParCoolActionEvent"));
        assertTrue(source.contains("ParCoolActionEvent.Start.Post"));
        assertTrue(source.contains("event.getAction().getEntry().id()"));
        assertTrue(source.contains("DistinctControlEpisode.qualifies(actionId)"));
        String policy = Files.readString(SOURCE_ROOT.resolve("learning/DistinctControlEpisode.java"));
        for (String id : new String[]{"dodge", "fast_run", "hang_on", "vault", "ride_zipline", "hang_down", "slide_down"}) {
            assertTrue(policy.contains("\"parcool:" + id + "\""), id);
        }
        assertTrue(source.contains("instanceof ServerPlayer"));
        assertTrue(episodes.contains("Player.PERSISTED_NBT_TAG"));
        assertTrue(episodes.contains("CustomControlEpisodeEvent.Kind.FIRST_ACCEPTED"));
        assertTrue(episodes.contains("CustomControlEpisodeEvent.Kind.DISTINCT_SECOND"));
    }

    @Test
    void publishesProviderOwnedEventsWithoutAThreadsDependency() throws IOException {
        final String episodes = Files.readString(SOURCE_ROOT.resolve("learning/CustomControlEpisodes.java"));
        assertTrue(episodes.contains("MinecraftForge.EVENT_BUS.post"));
        assertTrue(!episodes.contains("ThreadSignals"));
    }
}
