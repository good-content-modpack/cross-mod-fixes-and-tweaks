package com.goodcontent.crossmodfixes.compat;

import com.goodcontent.crossmodfixes.config.BcFixesConfig;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import java.util.function.Consumer;
import java.util.function.Predicate;

/** Adds a horizontal-only shell to vanilla ordinary-item pickup reach. */
public final class ExtendedItemPickup {
    private ExtendedItemPickup() {
    }

    @SubscribeEvent
    public static void onPlayerTick(final TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player)) {
            return;
        }
        // ItemEntity.playerTouch relies on Player.aiStep to enforce pickup eligibility.
        if (!player.isAlive() || player.isSpectator()) return;
        final double extraHorizontalRadius = BcFixesConfig.itemsExtraPickupHorizontalRadius();
        if (extraHorizontalRadius <= 0.0D) return;
        final AABB vanilla = vanillaPickupBounds(player);
        final AABB extended = extendHorizontally(vanilla, extraHorizontalRadius);
        touchRetained(player.level().getEntitiesOfClass(ItemEntity.class, extended),
                item -> !item.isRemoved() && !item.getBoundingBox().intersects(vanilla), item -> item.playerTouch(player));
    }

    static <T> void touchRetained(Iterable<T> candidates, Predicate<T> eligibleNow, Consumer<T> touch) {
        for (T candidate : candidates) if (eligibleNow.test(candidate)) touch.accept(candidate);
    }

    public static AABB vanillaPickupBounds(final ServerPlayer player) {
        final Entity vehicle = player.getVehicle();
        return vanillaPickupBounds(player.getBoundingBox(), vehicle != null && !vehicle.isRemoved()
                ? vehicle.getBoundingBox()
                : null);
    }

    public static AABB vanillaPickupBounds(final AABB playerBounds, final AABB vehicleBounds) {
        return vehicleBounds != null
                ? playerBounds.minmax(vehicleBounds).inflate(1.0D, 0.0D, 1.0D)
                : playerBounds.inflate(1.0D, 0.5D, 1.0D);
    }

    public static AABB extendHorizontally(final AABB vanilla, final double extraHorizontalRadius) {
        return vanilla.inflate(extraHorizontalRadius, 0.0D, extraHorizontalRadius);
    }
}
