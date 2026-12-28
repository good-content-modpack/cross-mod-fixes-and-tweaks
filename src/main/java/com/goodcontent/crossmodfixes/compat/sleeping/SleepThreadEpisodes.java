package com.goodcontent.crossmodfixes.compat.sleeping;

import com.goodcontent.crossmodfixes.BetterContentFixes;
import com.goodcontent.crossmodfixes.api.event.SleepTimelapseEvent;
import com.goodcontent.crossmodfixes.diagnostics.PlaytestDiagnostics;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import java.util.List;
import java.util.UUID;

/** Bridges Sleeping Overhaul's authoritative timelapse boundaries to optional Threads evidence. */
@Mod.EventBusSubscriber(modid = BetterContentFixes.MOD_ID)
public final class SleepThreadEpisodes {
    private static final String ROOT = "BetterContentSleepThreadEpisode";
    private static final String TOKEN = "token";
    private static final String SESSION = "session";
    private static final String STARTED_PUBLISHED = "startedPublished";
    private static final String DIMENSION = "dimension";
    private static final String HAS_POSITION = "hasPosition";
    private static final String POSITION = "position";
    private static final String ANGLE = "angle";
    private static final String FORCED = "forced";
    private final TimelapseParticipants<ServerPlayer> participants = new TimelapseParticipants<>();

    /** State resides on the exact MinecraftServer mixin instance, never in a static server reference. */
    public interface Owner {
        SleepThreadEpisodes cross_mod_fixes$sleepEpisodes();
    }

    public void update(final MinecraftServer server, final boolean active) {
        final Transition transition = transition(participants.active(), active);
        if (transition == Transition.NONE) return;
        var online = List.copyOf(server.getPlayerList().getPlayers());
        if (transition == Transition.START) {
            var session = participants.begin(online, ServerPlayer::isSleeping);
            for (ServerPlayer player : online) {
                if (session.contains(player)) start(player, session.id());
                else retire(player);
            }
        } else {
            var completed = participants.end(server.overworld().isDay());
            for (ServerPlayer player : online) {
                if (completed.successful() && completed.session().contains(player)) finish(player, completed.session().id());
                else retire(player);
            }
        }
    }

    public void interrupted() { participants.interrupt(); }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && player.server instanceof Owner owner
                && !owner.cross_mod_fixes$sleepEpisodes().participants.includes(player)) {
            // Offline and replaced player entities never complete a previous timelapse.
            retire(player);
        }
    }

    private static void retire(ServerPlayer player) {
        var persisted = player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        if (persisted.contains(ROOT)) {
            persisted.remove(ROOT);
            player.getPersistentData().put(Player.PERSISTED_NBT_TAG, persisted);
        }
    }

    static Transition transition(final boolean wasActive, final boolean active) {
        if (!wasActive && active) {
            return Transition.START;
        }
        if (wasActive && !active) {
            return Transition.FINISH;
        }
        return Transition.NONE;
    }

    static String episodeToken(
            final boolean continuingPersistedEpisode,
            final String persistedToken,
            final String generatedToken
    ) {
        if (canResume(continuingPersistedEpisode, persistedToken)) {
            return persistedToken;
        }
        return generatedToken;
    }

    static boolean canResume(boolean samePublishedEpisode, String persistedToken) {
        return samePublishedEpisode && validToken(persistedToken);
    }

    static void start(final ServerPlayer player, String session) {
        final CompoundTag persisted = player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        final CompoundTag prior = persisted.getCompound(ROOT);
        final String priorToken = prior.getString(TOKEN);
        final boolean continuing = canResume(prior.getBoolean(STARTED_PUBLISHED)
                && session.equals(prior.getString(SESSION)) && sameRespawnContract(player, prior), priorToken);
        final String token = episodeToken(
                continuing,
                priorToken,
                UUID.randomUUID().toString());
        if (!validToken(token)) {
            return;
        }

        final CompoundTag episode = respawnContract(player);
        episode.putString(TOKEN, token);
        episode.putString(SESSION, session);
        episode.putBoolean(STARTED_PUBLISHED, true);
        persisted.put(ROOT, episode);
        player.getPersistentData().put(Player.PERSISTED_NBT_TAG, persisted);
        if (!continuing) {
            MinecraftForge.EVENT_BUS.post(event(player, SleepTimelapseEvent.Kind.STARTED, token));
            if (PlaytestDiagnostics.LOG.enabled("sleep")) PlaytestDiagnostics.LOG.event(
                    "sleep", "sleep.episode", "server", "published", "started", null);
        }
    }

    static void finish(final ServerPlayer player, String session) {
        final CompoundTag persisted = player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        if (!persisted.contains(ROOT)) {
            return;
        }
        final CompoundTag episode = persisted.getCompound(ROOT);
        retire(player);
        if (!session.equals(episode.getString(SESSION))) return;
        if (!sameRespawnContract(player, episode)) {
            if (PlaytestDiagnostics.LOG.enabled("sleep")) PlaytestDiagnostics.LOG.event(
                    "sleep", "sleep.episode", "server", "deferred", "respawn_contract_changed", null);
            return;
        }
        final String token = episode.getString(TOKEN);
        if (!validToken(token) || !episode.getBoolean(STARTED_PUBLISHED)) {
            return;
        }
        MinecraftForge.EVENT_BUS.post(event(player, SleepTimelapseEvent.Kind.FINISHED, token));
        if (PlaytestDiagnostics.LOG.enabled("sleep")) PlaytestDiagnostics.LOG.event(
                "sleep", "sleep.episode", "server", "published", "finished", null);
    }

    private static SleepTimelapseEvent event(
            final ServerPlayer player,
            final SleepTimelapseEvent.Kind kind,
            final String token
    ) {
        return new SleepTimelapseEvent(
                player,
                kind,
                token,
                player.getRespawnDimension(),
                player.getRespawnPosition(),
                player.getRespawnAngle(),
                player.isRespawnForced());
    }

    private static CompoundTag respawnContract(final ServerPlayer player) {
        final CompoundTag contract = new CompoundTag();
        contract.putString(DIMENSION, player.getRespawnDimension().location().toString());
        final BlockPos position = player.getRespawnPosition();
        contract.putBoolean(HAS_POSITION, position != null);
        if (position != null) {
            contract.putLong(POSITION, position.asLong());
        }
        contract.putInt(ANGLE, Float.floatToIntBits(player.getRespawnAngle()));
        contract.putBoolean(FORCED, player.isRespawnForced());
        return contract;
    }

    private static boolean sameRespawnContract(final ServerPlayer player, final CompoundTag expected) {
        final BlockPos position = player.getRespawnPosition();
        return expected.getString(DIMENSION).equals(player.getRespawnDimension().location().toString())
                && expected.getBoolean(HAS_POSITION) == (position != null)
                && (position == null || expected.getLong(POSITION) == position.asLong())
                && expected.getInt(ANGLE) == Float.floatToIntBits(player.getRespawnAngle())
                && expected.getBoolean(FORCED) == player.isRespawnForced();
    }

    private static boolean validToken(final String value) {
        if (value == null || value.isBlank() || value.length() > 128) {
            return false;
        }
        for (int index = 0; index < value.length(); index++) {
            final char character = value.charAt(index);
            if (character < 0x21 || character > 0x7e) {
                return false;
            }
        }
        return true;
    }

    enum Transition {
        START,
        FINISH,
        NONE
    }

}
