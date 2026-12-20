package com.bettercontent.bettercompatfixes.mixin.bettergrass;

import com.bettercontent.bettercompatfixes.compat.SnowNeighbours;
import dev.ultimatchamp.bettergrass.config.BetterGrassifyConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.Block;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "dev.ultimatchamp.bettergrass.model.BetterGrassifyBakedModel", remap = false)
public abstract class SnowNeighbourMixin {
    @Inject(method = "snowNeighbour", at = @At("HEAD"), cancellable = true, require = 1, allow = 1, remap = false)
    private static void better_compat_fixes$lookup(BlockAndTintGetter view, BlockPos pos, CallbackInfoReturnable<Block> result) {
        var config = BetterGrassifyConfig.load();
        String mode = config.betterSnowMode.name();
        if (mode.equals("OPTIFINE") || mode.equals("LAMBDA")) {
            result.setReturnValue(SnowNeighbours.find(view, pos, config.snowLayers, mode.equals("LAMBDA")));
        }
    }
}
