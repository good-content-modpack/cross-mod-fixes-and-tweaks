package com.goodcontent.crossmodfixes.mixin.minecraft;

import com.goodcontent.crossmodfixes.compat.VanillaBoatPolicy;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.Boat;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Boat.class)
public abstract class BoatMixin {
    @Shadow(aliases = "f_38279_", remap = false) private Boat.Status status;

    @ModifyConstant(method = {"controlBoat", "m_38396_"}, remap = false,
            constant = @Constant(floatValue = 0.04F), require = 1)
    private float betterContentFixes$forwardThrust(final float vanillaThrust) {
        final Boat boat = (Boat) (Object) this;
        // Water retains 90% of velocity each tick: 0.0375 / (1 - 0.9) * 20 = 7.5 blocks/s.
        return status == Boat.Status.IN_WATER && VanillaBoatPolicy.appliesTo(boat)
                && boat.getControllingPassenger() instanceof Player ? 0.0375F : vanillaThrust;
    }

    @ModifyConstant(method = "hurt", constant = @Constant(floatValue = 40.0F))
    private float betterContentFixes$scaleVanillaDestructionThreshold(final float vanillaThreshold) {
        return VanillaBoatPolicy.destructionThreshold((Boat) (Object) this, vanillaThreshold);
    }

    /** Replaces the vessel item with partial materials while leaving vanilla destruction intact. */
    @Inject(method = "destroy", at = @At("HEAD"), cancellable = true)
    private void betterContentFixes$dropDestructionComponents(
            final DamageSource source,
            final CallbackInfo callback) {
        final Boat boat = (Boat) (Object) this;
        for (final var component : VanillaBoatPolicy.destructionComponents(boat)) {
            boat.spawnAtLocation(component);
        }
        if (VanillaBoatPolicy.suppressVesselDrop(boat)) {
            callback.cancel();
        }
    }
}
