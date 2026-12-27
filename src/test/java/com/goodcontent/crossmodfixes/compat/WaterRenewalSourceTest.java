package com.goodcontent.crossmodfixes.compat;

import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

final class WaterRenewalSourceTest {
    @BeforeAll static void registries() {
        SharedConstants.tryDetectVersion();
        try {
            Bootstrap.bootStrap();
        } catch (ExceptionInInitializerError failure) {
            // Cached Forge unit classpaths lack the transformed networking constructor.
            for (Throwable cause = failure; cause != null; cause = cause.getCause()) {
                if (cause instanceof NoSuchMethodException && cause.getMessage() != null
                        && cause.getMessage().startsWith("net.minecraftforge.network.NetworkEvent")) return;
            }
            throw failure;
        }
    }

    @Test void waterloggedSolidsEndAContinuousOceanColumn() {
        var floor = Blocks.OAK_SLAB.defaultBlockState().setValue(BlockStateProperties.WATERLOGGED, true);
        assertTrue(floor.getBlock().getFluidState(floor).isSource());
        assertFalse(eligible(floor));
        assertFalse(eligible(Blocks.WATER.defaultBlockState().setValue(LiquidBlock.LEVEL, 1)));
        assertFalse(eligible(Blocks.AIR.defaultBlockState()));
        for (var block : new net.minecraft.world.level.block.Block[] {
                Blocks.WATER, Blocks.KELP, Blocks.KELP_PLANT, Blocks.SEAGRASS, Blocks.TALL_SEAGRASS, Blocks.BUBBLE_COLUMN, Blocks.ICE}) {
            assertTrue(eligible(block.defaultBlockState()), block.toString());
        }
    }

    private static boolean eligible(BlockState state) {
        // The untransformed unit fixture can stop bootstrapping before state fluid caches exist.
        return WaterRenewal.naturalSource(state, state.getBlock().getFluidState(state));
    }
}
