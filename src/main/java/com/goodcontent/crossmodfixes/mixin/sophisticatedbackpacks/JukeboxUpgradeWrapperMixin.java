package com.goodcontent.crossmodfixes.mixin.sophisticatedbackpacks;

import com.goodcontent.crossmodfixes.compat.SophisticatedBackpackJukeboxAccess;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import net.p3pp3rf1y.sophisticatedcore.upgrades.jukebox.JukeboxUpgradeWrapper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Disables only legacy jukebox upgrades hosted by Sophisticated Backpacks. */
@Mixin(value = JukeboxUpgradeWrapper.class, remap = false)
public abstract class JukeboxUpgradeWrapperMixin {

    @Shadow
    public abstract boolean isPlaying();

    @Shadow
    public abstract void stop(LivingEntity entity);

    @Unique private ServerLevel gc$placedLevel;
    @Unique private BlockPos gc$placedPosition;

    @WrapOperation(method = "stop(Lnet/minecraft/world/entity/LivingEntity;)V", at = {
        @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;level()Lnet/minecraft/world/level/Level;"),
        @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;m_9236_()Lnet/minecraft/world/level/Level;")
    }, require = 1, allow = 1)
    private Level gc$stopLevel(LivingEntity carrier, Operation<Level> original) {
        return carrier == null && gc$placedLevel != null ? gc$placedLevel : original.call(carrier);
    }

    @WrapOperation(method = "stop(Lnet/minecraft/world/entity/LivingEntity;)V", at = {
        @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;position()Lnet/minecraft/world/phys/Vec3;"),
        @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;m_20182_()Lnet/minecraft/world/phys/Vec3;")
    }, require = 1, allow = 1)
    private Vec3 gc$stopPosition(LivingEntity carrier, Operation<Vec3> original) {
        return carrier == null && gc$placedPosition != null ? Vec3.atCenterOf(gc$placedPosition) : original.call(carrier);
    }

    private boolean betterContent$isBackpackJukebox() {
        return (Object) this instanceof SophisticatedBackpackJukeboxAccess access
                && access.betterContent$isBackpackJukebox();
    }

    @Inject(method = "isEnabled", at = @At("HEAD"), cancellable = true)
    private void betterContent$disableBackpackJukebox(final CallbackInfoReturnable<Boolean> callback) {
        if (betterContent$isBackpackJukebox()) {
            callback.setReturnValue(false);
        }
    }

    @Inject(method = "play(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;)V", at = @At("HEAD"), cancellable = true)
    private void betterContent$rejectBlockPlayback(final Level level, final BlockPos position, final CallbackInfo callback) {
        if (betterContent$isBackpackJukebox()) {
            callback.cancel();
        }
    }

    @Inject(method = "play(Lnet/minecraft/world/entity/Entity;)V", at = @At("HEAD"), cancellable = true)
    private void betterContent$rejectEntityPlayback(final Entity entity, final CallbackInfo callback) {
        if (betterContent$isBackpackJukebox()) {
            callback.cancel();
        }
    }

    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void betterContent$stopLegacyPlayback(final Entity entity, final Level level, final BlockPos position, final CallbackInfo callback) {
        if (!betterContent$isBackpackJukebox()) {
            return;
        }
        if (isPlaying()) {
            if (entity instanceof LivingEntity livingEntity) stop(livingEntity);
            else if (entity == null && position != null && level instanceof ServerLevel server) {
                gc$placedLevel = server;
                gc$placedPosition = position;
                try { stop(null); } // Reuse Core's packet, metadata and playlist cleanup without touching the disc.
                finally { gc$placedLevel = null; gc$placedPosition = null; }
            }
        }
        callback.cancel();
    }
}
