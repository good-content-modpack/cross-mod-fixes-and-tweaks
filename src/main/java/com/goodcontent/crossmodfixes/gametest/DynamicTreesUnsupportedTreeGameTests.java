package com.goodcontent.crossmodfixes.gametest;

import com.goodcontent.crossmodfixes.BetterContentFixes;
import com.goodcontent.crossmodfixes.compat.DynamicTreesSupportSweep;
import com.ferreusveritas.dynamictrees.entity.FallingTreeEntity;
import java.util.ArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@PrefixGameTestTemplate(false)
public final class DynamicTreesUnsupportedTreeGameTests {
    private DynamicTreesUnsupportedTreeGameTests() {
    }

    @GameTest(templateNamespace = BetterContentFixes.MOD_ID, template = "dynamic_trees_support_sweep", timeoutTicks = 1200)
    public static void allRegisteredSpeciesLoseSupport(final GameTestHelper helper) {
        DisposableGameTestWorld.require(helper);
        var level = helper.getLevel();
        var sentinel = helper.absolutePos(new BlockPos(-1, 2, 12));
        var previous = level.getBlockState(sentinel);
        var captures = new SweepEntities(level);
        MinecraftForge.EVENT_BUS.register(captures);
        try {
            level.setBlock(sentinel, Blocks.BARRIER.defaultBlockState(), 2);
            final var failures = DynamicTreesSupportSweep.run(helper);
            helper.assertTrue(failures.isEmpty(), String.join("; ", failures));
            helper.assertTrue(level.getBlockState(sentinel).is(Blocks.BARRIER), "Sweep must not clear outside its fixture");
            helper.succeed();
        } finally {
            MinecraftForge.EVENT_BUS.unregister(captures);
            captures.spawned.forEach(Entity::discard);
            level.setBlock(sentinel, previous, 2);
        }
    }

    public static final class SweepEntities {
        private final ServerLevel level;
        private final ArrayList<Entity> spawned = new ArrayList<>();

        SweepEntities(ServerLevel level) { this.level = level; }

        @SubscribeEvent public void joined(EntityJoinLevelEvent event) {
            if (event.getLevel() != level) return;
            if (event.getEntity() instanceof FallingTreeEntity || event.getEntity() instanceof ItemEntity) {
                spawned.add(event.getEntity());
            }
        }
    }
}
