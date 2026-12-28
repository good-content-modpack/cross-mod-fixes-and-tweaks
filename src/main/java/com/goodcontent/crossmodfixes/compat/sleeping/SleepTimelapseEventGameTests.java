package com.goodcontent.crossmodfixes.compat.sleeping;

import com.goodcontent.crossmodfixes.BetterContentFixes;
import com.goodcontent.crossmodfixes.api.event.SleepTimelapseEvent;
import com.mojang.authlib.GameProfile;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@PrefixGameTestTemplate(false)
public final class SleepTimelapseEventGameTests {
    private SleepTimelapseEventGameTests() {
    }

    @GameTest(templateNamespace = BetterContentFixes.MOD_ID, template = "empty")
    public static void publishesOneCorrelatedStartAndFinish(final GameTestHelper helper) {
        final ServerPlayer player = new ServerPlayer(
                helper.getLevel().getServer(),
                helper.getLevel(),
                new GameProfile(UUID.randomUUID(), "sleep-episode"));
        final Recorder recorder = new Recorder();
        MinecraftForge.EVENT_BUS.register(recorder);
        try {
            SleepThreadEpisodes.start(player, "first");
            SleepThreadEpisodes.start(player, "first");
            SleepThreadEpisodes.finish(player, "first");
            SleepThreadEpisodes.finish(player, "first");

            helper.assertTrue(recorder.events.size() == 2,
                    "duplicate updates must publish one start and one finish");
            final SleepTimelapseEvent started = recorder.events.get(0);
            final SleepTimelapseEvent finished = recorder.events.get(1);
            helper.assertTrue(started.kind() == SleepTimelapseEvent.Kind.STARTED,
                    "first boundary must be STARTED");
            helper.assertTrue(finished.kind() == SleepTimelapseEvent.Kind.FINISHED,
                    "second boundary must be FINISHED");
            helper.assertTrue(started.player() == player && finished.player() == player,
                    "events must expose the authoritative server player");
            helper.assertTrue(started.episodeId().equals(finished.episodeId()),
                    "start and finish must share the persisted episode ID");
            helper.assertTrue(started.respawnDimension().equals(finished.respawnDimension())
                            && java.util.Objects.equals(started.respawnPosition(), finished.respawnPosition())
                            && started.respawnAngle() == finished.respawnAngle()
                            && started.respawnForced() == finished.respawnForced(),
                    "the respawn contract must remain stable across the timelapse");
            SleepThreadEpisodes.start(player, "second");
            helper.assertTrue(!started.episodeId().equals(recorder.events.get(2).episodeId()),
                    "distinct episodes in the same server tick need unique IDs");
            var persisted = player.getPersistentData().getCompound(net.minecraft.world.entity.player.Player.PERSISTED_NBT_TAG);
            persisted.getCompound("BetterContentSleepThreadEpisode").remove("token");
            recorder.events.clear();
            SleepThreadEpisodes.start(player, "second");
            SleepThreadEpisodes.start(player, "second");
            SleepThreadEpisodes.finish(player, "second");
            helper.assertTrue(recorder.events.size() == 2
                            && recorder.events.get(0).kind() == SleepTimelapseEvent.Kind.STARTED
                            && recorder.events.get(1).kind() == SleepTimelapseEvent.Kind.FINISHED
                            && recorder.events.get(0).episodeId().equals(recorder.events.get(1).episodeId()),
                    "a saved published flag with no token must start a new complete pair");
            helper.succeed();
        } finally {
            MinecraftForge.EVENT_BUS.unregister(recorder);
        }
    }

    public static final class Recorder {
        private final List<SleepTimelapseEvent> events = new ArrayList<>();

        @SubscribeEvent
        public void onEpisode(final SleepTimelapseEvent event) {
            events.add(event);
        }
    }
}
