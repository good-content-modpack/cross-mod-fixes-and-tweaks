package com.goodcontent.crossmodfixes.mixin.thalassophobia;

import com.goodcontent.crossmodfixes.compat.RiverFishSpawns;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = {
    "net.mcreator.thalassophobia.entity.CatfishEntity",
    "net.mcreator.thalassophobia.entity.AlligatorGarEntity",
    "net.mcreator.thalassophobia.entity.MegapiranhaEntity"
}, remap = false)
abstract class RiverWaterPlacementMixin {
    // Only widen the two native literal-water checks, not the combined Forge predicate/result.
    @WrapOperation(method = "lambda$init$0", at = {
        @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/state/BlockState;is(Lnet/minecraft/world/level/block/Block;)Z", remap = false),
        @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/state/BlockState;m_60713_(Lnet/minecraft/world/level/block/Block;)Z", remap = false)
    }, remap = false, require = 2, allow = 2)
    private static boolean gc$literalRiverWater(BlockState state, Block expected, Operation<Boolean> original) {
        return original.call(state, expected) || RiverFishSpawns.matchesRiverWater(state, expected);
    }
}
