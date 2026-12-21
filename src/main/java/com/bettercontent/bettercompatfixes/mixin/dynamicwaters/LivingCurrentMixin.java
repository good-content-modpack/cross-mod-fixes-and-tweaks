package com.bettercontent.bettercompatfixes.mixin.dynamicwaters;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Group;
import org.spongepowered.asm.mixin.injection.Redirect;

@Pseudo
@Mixin(targets = "com.AdamNew.dynamicwaters.LivingCurrent", remap = false)
public abstract class LivingCurrentMixin {
    // During ChunkEvent.Load, getChunkNow can expose a chunk whose publication
    // still waits on this callback. Read that chunk directly: a second lookup
    // via Level.getFluidState can recursively wait for the same future.
    @Unique
    private static FluidState bettercontent$probeFluid(ServerLevel level, BlockPos pos) {
        var chunk = level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
        return chunk == null ? Fluids.EMPTY.defaultFluidState() : chunk.getFluidState(pos);
    }

    @Group(name = "riverProbe", min = 1, max = 1)
    @Redirect(method = "byRiver", require = 0, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/level/ServerLevel;m_6425_(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/material/FluidState;"))
    private static FluidState bettercontent$riverFluidSrg(ServerLevel level, BlockPos pos) {
        return bettercontent$probeFluid(level, pos);
    }

    @Group(name = "riverProbe", min = 1, max = 1)
    @Redirect(method = "byRiver", require = 0, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/level/ServerLevel;getFluidState(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/material/FluidState;"))
    private static FluidState bettercontent$riverFluid(ServerLevel level, BlockPos pos) {
        return bettercontent$probeFluid(level, pos);
    }
}
