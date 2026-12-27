package com.goodcontent.crossmodfixes.gametest;

import com.AdamNew.dynamicwaters.block.FlowOverrideBlock;
import com.AdamNew.dynamicwaters.registry.ModBlocks;
import com.goodcontent.crossmodfixes.BetterContentFixes;
import com.goodcontent.crossmodfixes.compat.WaterWheelCurrent;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.kinetics.waterwheel.WaterWheelBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.Set;

@PrefixGameTestTemplate(false)
public final class WaterWheelCurrentGameTests {
    private WaterWheelCurrentGameTests() {}

    @GameTest(templateNamespace = BetterContentFixes.MOD_ID, template = "empty")
    public static void wheelCapacityTracksCurrentNotBiome(GameTestHelper helper) {
        checkWheel(helper, AllBlocks.WATER_WHEEL.get(), 8);
        checkWheel(helper, AllBlocks.LARGE_WATER_WHEEL.get(), 4);
        if (ModList.get().isLoaded("dynamicwaters")) checkCurrentAuthority(helper);
        helper.succeed();
    }

    private static void checkCurrentAuthority(GameTestHelper helper) {
        // Toggle the provider's current at the same wet paddle without changing the biome.
        var level = helper.getLevel();
        BlockPos center = helper.absolutePos(new BlockPos(3, 4, 3));
        Set<BlockPos> offsets = Set.of(new BlockPos(0, -2, 0));
        BlockPos control = center.below();
        var override = ModBlocks.FLOW_OVERRIDE.get().defaultBlockState()
                .setValue(FlowOverrideBlock.FLOW_DIRECTION, FlowOverrideBlock.vec3ToDirection(1, 0))
                .setValue(FlowOverrideBlock.FLOW_ENABLED, true);
        level.setBlockAndUpdate(control.below(), Blocks.WATER.defaultBlockState());
        level.setBlockAndUpdate(control, override);
        int score = WaterWheelCurrent.sample(level, center, Direction.Axis.Z, offsets, 0);
        helper.assertTrue(score > 0, "Provider current must drive a submerged paddle");
        level.setBlockAndUpdate(control, override.setValue(FlowOverrideBlock.FLOW_DIRECTION,
                FlowOverrideBlock.vec3ToDirection(-1, 0)));
        helper.assertTrue(WaterWheelCurrent.sample(level, center, Direction.Axis.Z, offsets, score) == -score,
                "Reversing current must reverse the wheel without changing capacity");
        level.setBlockAndUpdate(control, override.setValue(FlowOverrideBlock.FLOW_ENABLED, false));
        helper.assertTrue(WaterWheelCurrent.sample(level, center, Direction.Axis.Z, offsets, score) == 0,
                "Water without a provider current must not generate");
    }

    private static void checkWheel(GameTestHelper helper, Block block, int rpm) {
        BlockPos pos = new BlockPos(2, 3, 2);
        helper.setBlock(pos, block);
        WaterWheelBlockEntity wheel = (WaterWheelBlockEntity) helper.getBlockEntity(pos);
        wheel.setFlowScoreAndUpdate(WaterWheelCurrent.NORMAL);
        float capacity = wheel.calculateAddedStressCapacity();
        helper.assertTrue(capacity > 0 && wheel.getGeneratedSpeed() == rpm, "Normal current must drive the wheel");
        wheel.setFlowScoreAndUpdate(2 * WaterWheelCurrent.NORMAL);
        helper.assertTrue(wheel.calculateAddedStressCapacity() == 2 * capacity && wheel.getGeneratedSpeed() == rpm,
                "Stronger current must change capacity, not RPM");
        wheel.setFlowScoreAndUpdate(-2 * WaterWheelCurrent.NORMAL);
        helper.assertTrue(wheel.calculateAddedStressCapacity() == 2 * capacity && wheel.getGeneratedSpeed() == -rpm,
                "Reversing the flow score must reverse RPM and preserve SU");
        wheel.determineAndApplyFlowScore();
        helper.assertTrue(wheel.getGeneratedSpeed() == 0 && wheel.calculateAddedStressCapacity() == 0,
                "Dry paddles must stop generation regardless of biome");
        helper.setBlock(pos, Blocks.AIR);
    }
}
