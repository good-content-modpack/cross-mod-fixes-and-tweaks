package com.goodcontent.crossmodfixes.compat;

import com.goodcontent.crossmodfixes.BetterContentFixes;
import com.goodcontent.crossmodfixes.config.BcFixesConfig;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.config.ModConfigEvent;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;
import net.minecraftforge.server.ServerLifecycleHooks;

/** An explicit server value for client mining prediction; the client COMMON file is never consulted. */
public final class DynamicTreesHardnessSync {
    private record Settings(boolean speciesHardness) {}
    private static volatile Boolean received;

    private DynamicTreesHardnessSync() {}

    public static boolean enabled(BlockGetter world) {
        return world instanceof Level level && (level.isClientSide()
                ? Boolean.TRUE.equals(received)
                : BcFixesConfig.dynamicTreesSpeciesHardness());
    }

    public static void register(IEventBus modBus) {
        SimpleChannel channel = NetworkRegistry.newSimpleChannel(
                ResourceLocation.fromNamespaceAndPath(BetterContentFixes.MOD_ID, "tree_hardness"),
                () -> "1", "1"::equals, "1"::equals);
        channel.messageBuilder(Settings.class, 0, NetworkDirection.PLAY_TO_CLIENT)
                .encoder((settings, buf) -> buf.writeBoolean(settings.speciesHardness()))
                .decoder(buf -> new Settings(buf.readBoolean()))
                .consumerMainThread((settings, context) -> received = settings.speciesHardness())
                .add();
        MinecraftForge.EVENT_BUS.<PlayerEvent.PlayerLoggedInEvent>addListener(event -> {
            if (event.getEntity() instanceof ServerPlayer player && !(player instanceof FakePlayer)) {
                channel.send(PacketDistributor.PLAYER.with(() -> player), new Settings(BcFixesConfig.dynamicTreesSpeciesHardness()));
            }
        });
        modBus.<ModConfigEvent.Reloading>addListener(event -> {
            if (event.getConfig().getSpec() != BcFixesConfig.SPEC) return;
            var server = ServerLifecycleHooks.getCurrentServer();
            if (server != null) server.execute(() -> channel.send(PacketDistributor.ALL.noArg(),
                    new Settings(BcFixesConfig.dynamicTreesSpeciesHardness())));
        });
    }

    @Mod.EventBusSubscriber(modid = BetterContentFixes.MOD_ID, value = Dist.CLIENT)
    public static final class ClientLifecycle {
        @SubscribeEvent
        public static void logout(ClientPlayerNetworkEvent.LoggingOut event) { received = null; }
    }
}
