package com.goodcontent.crossmodfixes.compat.stamina;

import com.alrex.parcool.api.action.ParCoolActionEvent;
import com.alrex.parcool.api.action.StaminaConsumption.Type;
import com.alrex.parcool.common.Parkourability;
import com.alrex.parcool.common.stamina.impl.ParCoolStamina;
import com.goodcontent.crossmodfixes.BetterContentFixes;
import com.goodcontent.crossmodfixes.mixin.stamina.PoolAccess;
import java.util.WeakHashMap;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.network.*;
import net.minecraftforge.network.simple.SimpleChannel;

public final class SharedStamina {
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            ResourceLocation.fromNamespaceAndPath(BetterContentFixes.MOD_ID, "stamina"), () -> "1", "1"::equals, "1"::equals);
    private record Balance(int entity, double value, int cooldown, boolean exhausted) {}
    private record DashCost() {}
    private static final WeakHashMap<ServerPlayer, Balance> last = new WeakHashMap<>();
    private SharedStamina() {}

    public static ParCoolStamina pool(Player player) {
        if (player == null) return null;
        var ability = Parkourability.get(player);
        return ability != null && ability.getStamina() instanceof ParCoolStamina pool ? pool : null;
    }

    public static void register() {
        MinecraftForge.EVENT_BUS.register(SharedStamina.class);
        CHANNEL.messageBuilder(Balance.class, 0, NetworkDirection.PLAY_TO_CLIENT)
                .encoder((m, b) -> b.writeVarInt(m.entity).writeDouble(m.value).writeInt(m.cooldown).writeBoolean(m.exhausted))
                .decoder(b -> new Balance(b.readVarInt(), b.readDouble(), b.readInt(), b.readBoolean()))
                .consumerMainThread((m, ctx) -> {
                    Client.apply(m);
                    ctx.get().setPacketHandled(true);
                }).add();
        CHANNEL.messageBuilder(DashCost.class, 1, NetworkDirection.PLAY_TO_SERVER)
                .encoder((m, b) -> {}).decoder(b -> new DashCost())
                .consumerMainThread((m, ctx) -> {
                    var player = ctx.get().getSender();
                    var pool = pool(player);
                    if (pool != null && player.isAlive()) pool.consume(StaminaUnits.DASH_COST);
                    ctx.get().setPacketHandled(true);
                }).add();
    }

    public static void dash() { CHANNEL.sendToServer(new DashCost()); }

    private static final class Client {
        static void apply(Balance m) {
            var player = net.minecraft.client.Minecraft.getInstance().player;
            if (player == null || player.getId() != m.entity) return;
            var pool = pool(player);
            if (pool == null) return;
            pool.setValue(m.value);
            ((PoolAccess) pool).gc$cooldown(m.cooldown);
            ((PoolAccess) pool).gc$exhausted(m.exhausted);
        }
    }

    // Only START and FINISH are client-only in native Action. WORKING calls takeCost on both sides.
    @SubscribeEvent public static void start(ParCoolActionEvent.Start.Post event) { charge(event, Type.START); }
    @SubscribeEvent public static void finish(ParCoolActionEvent.Finish.Post event) { charge(event, Type.FINISH); }
    private static void charge(ParCoolActionEvent event, Type phase) {
        if (!(event.getPlayer() instanceof ServerPlayer player)) return;
        var pool = pool(player);
        if (pool == null) return;
        double amount = Parkourability.get(player).getCost(event.getAction().getEntry(), phase);
        if (amount > 0) pool.consume(amount);
    }

    @SubscribeEvent public static void tick(TickEvent.PlayerTickEvent event) {
        if (!(event.player instanceof ServerPlayer player) || !player.isAlive()) return;
        var pool = pool(player);
        if (pool == null) return;
        if (event.phase == TickEvent.Phase.START) {
            pool.tick();
            return;
        }
        var balance = new Balance(player.getId(), pool.value(), Math.max(0, ((PoolAccess) pool).gc$cooldown()), pool.isExhausted());
        if (!balance.equals(last.put(player, balance)) || player.tickCount % 20 == 0)
            CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), balance);
    }
}
