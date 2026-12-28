package com.goodcontent.crossmodfixes.compat;

import com.goodcontent.crossmodfixes.BetterContentFixes;
import com.goodcontent.crossmodfixes.config.BcFixesConfig;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Predicate;
import java.util.function.Supplier;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = BetterContentFixes.MOD_ID)
public final class LostCitiesC2meDhSerialization {
    private static final ResourceLocation LOSTCITY_DIMENSION = new ResourceLocation("lostcities", "lostcity");
    private static final ReentrantLock LOSTCITY_GENERATION_LOCK = new ReentrantLock();
    private static final GenerationLifecycle LIFETIME = new GenerationLifecycle();

    private static final class Managed {
        static final boolean ENABLED = ModList.get().isLoaded("c2me")
                && ModList.get().getModContainerById("lostcities").map(container ->
                    "1.20-7.4.11".equals(container.getModInfo().getVersion().toString())).orElse(false);
    }

    private LostCitiesC2meDhSerialization() {
    }

    public static boolean shouldSerialize(final WorldGenLevel level) {
        return BcFixesConfig.lostCitiesSerializeDhC2meFeaturePlacement()
                && LOSTCITY_DIMENSION.equals(level.getLevel().dimension().location());
    }

    public static <T> T withGenerationLifetime(WorldGenLevel level, Supplier<T> work) {
        if (!Managed.ENABLED || !LOSTCITY_DIMENSION.equals(level.getLevel().dimension().location())) return work.get();
        // Rejected late work never falsely reports a successful decoration stage.
        return LIFETIME.generate(level.getLevel().getServer(), work);
    }

    public static void beginServerStarting(MinecraftServer server, Runnable initialize) {
        if (Managed.ENABLED) LIFETIME.start(server, () -> runSerialized(initialize));
        else runSerialized(initialize);
    }

    public static void beginServerStopping(MinecraftServer server, Runnable cleanup) {
        if (Managed.ENABLED) LIFETIME.deferCleanup(server, cleanup);
        else runSerialized(cleanup);
    }

    @SubscribeEvent
    public static void afterWorldsClosed(ServerStoppedEvent event) {
        LIFETIME.close(event.getServer());
    }

    public static boolean dependenciesAvailable(
            final boolean enabled,
            final Predicate<String> modLoaded) {
        return enabled && modLoaded.test("lostcities") && modLoaded.test("c2me");
    }

    public static void runSerialized(final Runnable operation) {
        LOSTCITY_GENERATION_LOCK.lock();
        try {
            operation.run();
        } finally {
            LOSTCITY_GENERATION_LOCK.unlock();
        }
    }

    public static <T> T callSerialized(final Supplier<T> operation) {
        LOSTCITY_GENERATION_LOCK.lock();
        try {
            return operation.get();
        } finally {
            LOSTCITY_GENERATION_LOCK.unlock();
        }
    }
}
