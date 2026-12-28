package com.goodcontent.crossmodfixes.client;

import com.goodcontent.crossmodfixes.deepvoid.DeepVoidCompassSearch;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** Client-only, transient per-connection state. No compass NBT or lodestone target is changed. */
public final class DeepVoidCompassTarget {
    private static java.lang.ref.WeakReference<ClientPacketListener> owner = new java.lang.ref.WeakReference<>(null);
    private static BlockPos origin;
    private static BlockPos target;
    private static long received;
    private DeepVoidCompassTarget() { }

    public static void accept(BlockPos from, BlockPos to) {
        var minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        owner = new java.lang.ref.WeakReference<>(minecraft.getConnection());
        origin = from.immutable();
        target = to.immutable();
        received = level == null ? 0 : level.getGameTime();
    }

    public static GlobalPos select(GlobalPos vanilla, ClientLevel level, ItemStack stack, Entity entity) {
        var minecraft = Minecraft.getInstance();
        var connection = minecraft.getConnection();
        if (connection == null || owner.get() != connection || target == null || origin == null
                || entity == null || entity != minecraft.player
                || !DeepVoidCompassSearch.eligible(stack, level.dimension(), entity.getY())
                || level.getGameTime() - received < 0 || level.getGameTime() - received > 6000
                || DeepVoidCompassSearch.horizontalDistanceSquared(origin, entity.blockPosition()) >= 32L * 32L) return vanilla;
        return GlobalPos.of(Level.OVERWORLD, target);
    }
}
