package com.goodcontent.crossmodfixes.gametest;

import com.goodcontent.crossmodfixes.BetterContentFixes;
import com.goodcontent.crossmodfixes.compat.FarmlandTrampleProtection;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@PrefixGameTestTemplate(false)
public final class FarmlandTrampleProtectionGameTests {
    private FarmlandTrampleProtectionGameTests() {
    }

    @GameTest(templateNamespace = BetterContentFixes.MOD_ID, template = "empty", timeoutTicks = 200)
    public static void farmlandTrampleIsCanceled(final GameTestHelper helper) {
        final BlockPos relative = new BlockPos(2, 2, 2);
        final BlockPos farmlandPos = helper.absolutePos(relative);
        helper.setBlock(relative, Blocks.FARMLAND.defaultBlockState());
        final var actual = helper.getLevel().getBlockState(farmlandPos);
        helper.assertTrue(actual.is(Blocks.FARMLAND), "farmland must be present at the event position");
        final FallingBlockEntity entity = new FallingBlockEntity(EntityType.FALLING_BLOCK, helper.getLevel());
        final BlockEvent.FarmlandTrampleEvent event = new BlockEvent.FarmlandTrampleEvent(
                helper.getLevel(),
                farmlandPos,
                actual,
                1.5f,
                entity
        );

        FarmlandTrampleProtection.onFarmlandTrample(event);
        if (!event.isCanceled()) {
            helper.fail("Expected farmland trample to be canceled");
            return;
        }
        helper.succeed();
    }
}
