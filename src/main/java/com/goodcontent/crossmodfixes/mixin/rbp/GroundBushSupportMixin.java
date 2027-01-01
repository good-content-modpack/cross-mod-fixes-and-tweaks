package com.goodcontent.crossmodfixes.mixin.rbp;

import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import xbigellx.rbp.internal.level.RBPLevel;
import xbigellx.rbp.internal.physics.BlockProcessingOptions;
import xbigellx.rbp.internal.physics.ProcessedBlock;
import xbigellx.rbp.internal.physics.ProcessedBlockOperation;
import xbigellx.rbp.internal.physics.engine.RuleBasedPhysicsEngine;
import xbigellx.realisticphysics.internal.level.block.RPBlockContext;

/** Midgard's ground bushes use branch fences that have no load-bearing RBP definition. */
@Mixin(value = RuleBasedPhysicsEngine.class, remap = false)
public abstract class GroundBushSupportMixin {
    @Unique private static final TagKey<Block> bc$soil =
            BlockTags.create(ResourceLocation.fromNamespaceAndPath("midgard", "surface_blocks"));

    @Inject(method = "processBlock", at = @At("RETURN"), cancellable = true, require = 1)
    private void bc$groundBush(RBPLevel level, RPBlockContext leaf, BlockProcessingOptions options,
            Consumer<ProcessedBlock> processed, CallbackInfoReturnable<ProcessedBlockOperation> result) {
        if (result.getReturnValue() != ProcessedBlockOperation.FALL) return;
        var state = leaf.blockState();
        if (!(state.is(Blocks.ACACIA_LEAVES) || state.is(Blocks.MANGROVE_LEAVES) || state.is(Blocks.SPRUCE_LEAVES))
                || state.getValue(LeavesBlock.PERSISTENT)) return;
        // Only direct contacts (including diagonals) with a rooted stem. No leaf chains,
        // no loading neighbors, and no changes to the support available to other blocks.
        var pos = leaf.pos();
        for (var stem : BlockPos.betweenClosed(pos.offset(-1, -1, -1), pos.offset(1, 0, 1))) {
            if (!level.chunkExists(new ChunkPos(stem))) continue;
            var id = BuiltInRegistries.BLOCK.getKey(level.getBlockState(stem).getBlock());
            if (id.getNamespace().equals("midgard") && (id.getPath().equals("acacia_branch")
                    || id.getPath().equals("pine_branch")) && level.getBlockState(stem.below()).is(bc$soil)) {
                result.setReturnValue(ProcessedBlockOperation.NONE);
                return;
            }
        }
    }
}
