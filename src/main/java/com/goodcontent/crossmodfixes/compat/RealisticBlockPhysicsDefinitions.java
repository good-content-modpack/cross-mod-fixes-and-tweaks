package com.goodcontent.crossmodfixes.compat;

import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.FlowerBlock;
import net.minecraft.world.level.block.state.BlockState;

/** State predicate retained for OptionalIntegrationGameTests. Rotavision owns the live catalog filter. */
public final class RealisticBlockPhysicsDefinitions {
    private RealisticBlockPhysicsDefinitions() {
    }

    public static boolean isSupportedState(final BlockState state) {
        return state != null
                && state.getBlock() != Blocks.AIR
                && !state.canBeReplaced()
                && !state.liquid()
                && !(state.getBlock() instanceof BushBlock)
                && !(state.getBlock() instanceof FlowerBlock);
    }
}
