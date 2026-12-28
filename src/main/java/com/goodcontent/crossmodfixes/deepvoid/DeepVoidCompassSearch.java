package com.goodcontent.crossmodfixes.deepvoid;

import com.mojang.logging.LogUtils;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.CompassItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.ChunkStatus;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.OnDatapackSyncEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/** Bounded asynchronous metadata lookup. Never requests BIOMES, NOISE, FEATURES or FULL chunks. */
public final class DeepVoidCompassSearch {
    public static final int SEARCH_REGIONS = 8;
    private static final Map<MinecraftServer, Service> SERVICES = new WeakHashMap<>();
    private DeepVoidCompassSearch() { }

    public static boolean eligible(ItemStack stack, ResourceKey<Level> dimension, double y) {
        return inSearchArea(dimension, y) && plainCompass(stack);
    }
    private static boolean inSearchArea(ResourceKey<Level> dimension, double y) {
        return dimension.equals(Level.OVERWORLD) && y < 0;
    }
    private static boolean plainCompass(ItemStack stack) {
        return stack.is(Items.COMPASS) && !CompassItem.isLodestoneCompass(stack);
    }
    public static long horizontalDistanceSquared(BlockPos a, BlockPos b) {
        long x = (long) a.getX() - b.getX(), z = (long) a.getZ() - b.getZ();
        return x * x + z * z;
    }

    public static List<ChunkPos> candidates(long seed, BlockPos origin, RandomSpreadStructurePlacement placement) {
        int spacing = placement.spacing();
        int rx = Math.floorDiv(origin.getX() >> 4, spacing), rz = Math.floorDiv(origin.getZ() >> 4, spacing);
        List<ChunkPos> result = new ArrayList<>();
        for (int x = -SEARCH_REGIONS; x <= SEARCH_REGIONS; x++) for (int z = -SEARCH_REGIONS; z <= SEARCH_REGIONS; z++) {
            result.add(placement.getPotentialStructureChunk(seed, (rx + x) * spacing, (rz + z) * spacing));
        }
        result.sort(Comparator.comparingLong(pos -> horizontalDistanceSquared(origin,
                new BlockPos(pos.getMiddleBlockX(), 0, pos.getMiddleBlockZ()))));
        return result;
    }

    @SubscribeEvent public static void tick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        MinecraftServer server = event.getServer();
        if (server.getTickCount() % 10 != 0) return;
        Service service = SERVICES.computeIfAbsent(server, ignored -> new Service());
        service.tick(server);
    }
    @SubscribeEvent public static void stopped(ServerStoppedEvent event) { SERVICES.remove(event.getServer()); }
    @SubscribeEvent public static void loggedOut(net.minecraftforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            Service service = SERVICES.get(player.server);
            if (service != null) service.jobs.remove(player.getUUID());
        }
    }
    @SubscribeEvent public static void reloaded(OnDatapackSyncEvent event) {
        if (event.getPlayer() == null) {
            Service service = SERVICES.get(event.getPlayerList().getServer());
            if (service != null) {
                service.epoch++;
                service.jobs.clear();
                service.cache.clear();
                // Keep the in-flight slot reserved until its old request actually finishes.
                for (ServerPlayer player : event.getPlayerList().getPlayers()) DeepVoidCompassNetwork.send(player, player.blockPosition(), null);
            }
        }
    }

    public static CompletableFuture<java.util.Optional<BlockPos>> requestStart(
            ServerLevel level, ChunkPos candidate, net.minecraft.world.level.levelgen.structure.Structure structure) {
        var chunks = level.getChunkSource();
        // On the server thread getChunkFuture itself waits via managedBlock. Its off-thread
        // branch only enqueues the request. Read the resulting chunk back on the server.
        return CompletableFuture.supplyAsync(() ->
                        chunks.getChunkFuture(candidate.x, candidate.z, ChunkStatus.STRUCTURE_STARTS, true))
                .thenCompose(future -> future)
                .thenApplyAsync(result -> {
                    var chunk = result.left().orElseThrow(() -> new IllegalStateException("Structure metadata unavailable: " + candidate));
                    var start = chunk.getStartForStructure(structure);
                    return start != null && start.isValid()
                            ? java.util.Optional.of(new BlockPos(candidate.getMiddleBlockX(), level.getMinBuildHeight(), candidate.getMiddleBlockZ()))
                            : java.util.Optional.empty();
                }, level.getServer());
    }

    private static boolean stillEligible(ServerPlayer player, ServerLevel level) {
        return player.connection != null && !player.hasDisconnected() && player.serverLevel() == level
                && inSearchArea(level.dimension(), player.getY())
                && (player.getInventory().items.stream().anyMatch(DeepVoidCompassSearch::plainCompass)
                || player.getInventory().offhand.stream().anyMatch(DeepVoidCompassSearch::plainCompass));
    }

    static final class Job {
        final java.lang.ref.WeakReference<ServerPlayer> owner;
        final BlockPos origin;
        final List<ChunkPos> candidates;
        int next;
        boolean complete;
        int completedAt;
        int retryAt, failures;
        Job(ServerPlayer player, BlockPos origin, List<ChunkPos> candidates) {
            this.owner = new java.lang.ref.WeakReference<>(player);
            this.origin = origin.immutable(); this.candidates = candidates;
        }
        boolean nearby(BlockPos playerPosition) { return horizontalDistanceSquared(origin, playerPosition) < 32L * 32L; }
        boolean shouldRefresh(BlockPos playerPosition, int now) {
            return !nearby(playerPosition) || (complete && now - completedAt >= 6000);
        }
        boolean ready(int now) { return !complete && (failures == 0 || now - retryAt >= 0); }
        void retry(int now) {
            next--;
            failures = Math.min(5, failures + 1);
            retryAt = now + Math.min(200, 20 << (failures - 1));
        }
        void finished(int now) {
            complete = true;
            completedAt = now;
        }
    }
    private record Found(BlockPos target, int tick) { }
    private record SearchRequest(ServerPlayer player, Job job, ChunkPos candidate, int epoch) {}
    private static final class Service {
        final Map<UUID, Job> jobs = new HashMap<>();
        final LinkedHashMap<Long, Found> cache = new LinkedHashMap<>();
        final CompassRequestWindow<SearchRequest> window = new CompassRequestWindow<>();
        int cursor;
        int epoch;

        void tick(MinecraftServer server) {
            var roster = server.getPlayerList();
            var players = roster.getPlayers();
            jobs.keySet().removeIf(id -> roster.getPlayer(id) == null);
            final ServerLevel level = server.overworld();
            int now = server.getTickCount();
            var expired = window.expire(now);
            if (expired != null) failed(server, level, expired.work(), new java.util.concurrent.TimeoutException("metadata request deadline"));
            if (players.isEmpty()) return;
            final var registry = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
            final var holder = registry.getHolder(DeepVoidStructures.KEY);
            if (holder.isEmpty() || !server.getWorldData().worldGenOptions().generateStructures()) return;
            final var placements = level.getChunkSource().getGeneratorState().getPlacementsForStructure(holder.get());
            final var placement = placements.stream().filter(RandomSpreadStructurePlacement.class::isInstance)
                    .map(RandomSpreadStructurePlacement.class::cast).findFirst();
            if (placement.isEmpty()) return;
            for (ServerPlayer player : players) {
                boolean active = stillEligible(player, level);
                if (!active) {
                    if (jobs.remove(player.getUUID()) != null) DeepVoidCompassNetwork.send(player, player.blockPosition(), null);
                    continue;
                }
                Job job = jobs.get(player.getUUID());
                if (job == null || job.owner.get() != player || job.shouldRefresh(player.blockPosition(), now)) {
                    var possible = candidates(level.getSeed(), player.blockPosition(), placement.get()).stream()
                            .filter(pos -> level.getWorldBorder().isWithinBounds(new BlockPos(pos.getMiddleBlockX(), 0, pos.getMiddleBlockZ())))
                            .toList();
                    job = new Job(player, player.blockPosition(), possible);
                    jobs.put(player.getUUID(), job);
                    DeepVoidCompassNetwork.send(player, job.origin, null);
                }
            }
            if (!window.canStart() || jobs.isEmpty()) return;
            // Round-robin across players; one global in-flight request, at most one new request / 10 ticks.
            for (int i = 0; i < players.size(); i++) {
                ServerPlayer player = players.get(Math.floorMod(cursor++, players.size()));
                Job job = jobs.get(player.getUUID());
                if (job == null || !job.ready(now)) continue;
                for (int budget = 0; budget < 16 && job.next < job.candidates.size(); budget++) {
                    ChunkPos candidate = job.candidates.get(job.next++);
                    Found known = cache.get(candidate.toLong());
                    if (known != null && server.getTickCount() - known.tick < 1200) {
                        if (known.target != null) { finish(player, job, known.target); break; }
                        continue;
                    }
                    var work = new SearchRequest(player, job, candidate, epoch);
                    var request = window.begin(work, now);
                    // STRUCTURE_STARTS only. A timeout retires logical ownership, but never
                    // assumes Forge's underlying native future can be cancelled safely.
                    requestStart(level, candidate, holder.get().value())
                            .whenComplete((result, failure) -> server.execute(() -> {
                                if (!window.complete(request) || SERVICES.get(server) != this || work.epoch() != epoch) return;
                                if (failure != null) { failed(server, level, work, failure); return; }
                                if (!current(server, level, work)) return;
                                job.failures = 0;
                                BlockPos target = result.orElse(null);
                                cache.put(candidate.toLong(), new Found(target, server.getTickCount()));
                                while (cache.size() > 512) cache.remove(cache.keySet().iterator().next());
                                if (target != null) finish(player, job, target);
                            }));
                    return;
                }
                if (!job.complete && job.next >= job.candidates.size()) finish(player, job, null);
            }
        }
        private boolean current(MinecraftServer server, ServerLevel level, SearchRequest work) {
            var player = work.player();
            var id = player.getUUID();
            if (work.epoch() != epoch || jobs.get(id) != work.job()) return false;
            if (server.getPlayerList().getPlayer(id) == player && stillEligible(player, level)
                    && work.job().nearby(player.blockPosition())) return true;
            jobs.remove(id, work.job());
            return false;
        }

        private void failed(MinecraftServer server, ServerLevel level, SearchRequest work, Throwable failure) {
            if (!current(server, level, work)) return;
            var job = work.job();
            if (job.failures == 0) LogUtils.getLogger().warn("Deep Void compass metadata lookup failed at {}; retrying", work.candidate(), failure);
            // Preserve nearest-first order: an unknown nearer candidate must be retried.
            job.retry(server.getTickCount());
        }

        void finish(ServerPlayer player, Job job, BlockPos target) {
            job.finished(player.server.getTickCount());
            DeepVoidCompassNetwork.send(player, job.origin, target);
        }
    }
}
