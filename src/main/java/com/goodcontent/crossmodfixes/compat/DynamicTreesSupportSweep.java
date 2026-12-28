package com.goodcontent.crossmodfixes.compat;

import com.ferreusveritas.dynamictrees.api.TreeHelper;
import com.ferreusveritas.dynamictrees.tree.species.Species;
import com.goodcontent.crossmodfixes.gametest.DisposableGameTestWorld;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;
import java.util.Iterator;

public final class DynamicTreesSupportSweep {
    private static final List<Block> SOIL_CANDIDATES = List.of(
            Blocks.GRASS_BLOCK,
            Blocks.DIRT,
            Blocks.PODZOL,
            Blocks.ROOTED_DIRT,
            Blocks.MUD,
            Blocks.MOSS_BLOCK,
            Blocks.MYCELIUM,
            Blocks.SAND,
            Blocks.RED_SAND,
            Blocks.TERRACOTTA,
            Blocks.NETHERRACK,
            Blocks.CRIMSON_NYLIUM,
            Blocks.WARPED_NYLIUM,
            Blocks.SOUL_SOIL,
            Blocks.SOUL_SAND
    );
    private static final int CLEAR_RADIUS = 8;
    private static final int CLEAR_HEIGHT = 32;

    private DynamicTreesSupportSweep() {
    }

    public static Session start(final GameTestHelper helper) {
        DisposableGameTestWorld.require(helper);
        final ServerLevel level = helper.getLevel();
        final BlockPos relativeRoot = new BlockPos(12, 2, 12);
        // Verify the entire clear volume is actually in the fixture before writing anything.
        final var blocks = new java.util.HashSet<BlockPos>();
        helper.forEveryBlockInStructure(pos -> blocks.add(pos.immutable()));
        helper.assertTrue(blocks.contains(relativeRoot.offset(-CLEAR_RADIUS, -1, -CLEAR_RADIUS))
                        && blocks.contains(relativeRoot.offset(CLEAR_RADIUS, CLEAR_HEIGHT, CLEAR_RADIUS)),
                "Dynamic Trees sweep requires its dedicated 25 x 35 x 25 fixture");
        return new Session(level, helper.absolutePos(relativeRoot), Species.REGISTRY.getAll().iterator());
    }

    private static boolean shouldSkipSpecies(final ResourceLocation speciesId) {
        final String path = speciesId.getPath();
        return path.endsWith("_undergrowth") || path.contains("mushroom");
    }

    public static final class Session {
        private final ServerLevel level;
        private final BlockPos root;
        private final Iterator<? extends Species> remaining;
        private final List<String> failures = new ArrayList<>();
        private final SweepAttemptBudget budget = new SweepAttemptBudget();
        private Species species;
        private int soilIndex;

        private Session(ServerLevel level, BlockPos root, Iterator<? extends Species> remaining) {
            this.level = level;
            this.root = root;
            this.remaining = remaining;
        }

        /** At most one placement attempt per test tick, including on retry. */
        public boolean step(long tick) {
            if (!budget.enter(tick)) return false;
            if (species == null) {
                if (!remaining.hasNext()) return true;
                species = remaining.next();
                soilIndex = 0;
            }
            var id = species.getRegistryName();
            if (id == null || "null".equals(id.getPath()) || shouldSkipSpecies(id)) {
                species = null;
            } else {
                var sapling = species.getSapling().orElse(null);
                if (sapling == null) {
                    failures.add(id + " did not generate a rooted tree");
                    species = null;
                } else {
                    attempt(id, sapling);
                }
            }
            return false;
        }

        private void attempt(ResourceLocation id, Block sapling) {
            var saplingPos = root.above();
            try {
                level.setBlock(root, SOIL_CANDIDATES.get(soilIndex++).defaultBlockState(), Block.UPDATE_ALL);
                level.setBlock(saplingPos, sapling.defaultBlockState(), Block.UPDATE_ALL);
                boolean generated = species.transitionToTree(level, saplingPos)
                        && TreeHelper.isRooty(level.getBlockState(root)) && hasBranchNear(level, root);
                if (generated) {
                    level.setBlock(root.below(), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                    DynamicTreesUnsupportedTreeFallover.destroyUnsupportedTree(level, root);
                    if (TreeHelper.isRooty(level.getBlockState(root))) failures.add(id + " root survived support loss");
                    species = null;
                } else if (soilIndex == SOIL_CANDIDATES.size()) {
                    failures.add(id + " did not generate a rooted tree");
                    species = null;
                }
            } finally {
                clearChangedTestCells(level, root);
            }
        }

        public void prepare() { clearChangedTestCells(level, root); }
        public List<String> failures() { return List.copyOf(failures); }
    }

    private static boolean hasBranchNear(final ServerLevel level, final BlockPos rootPos) {
        for (int y = 1; y <= 12; y++) {
            for (int x = -2; x <= 2; x++) {
                for (int z = -2; z <= 2; z++) {
                    if (TreeHelper.isBranch(level.getBlockState(rootPos.offset(x, y, z)))) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private static void clearChangedTestCells(final ServerLevel level, final BlockPos rootPos) {
        final BlockPos min = rootPos.offset(-CLEAR_RADIUS, -1, -CLEAR_RADIUS);
        final BlockPos max = rootPos.offset(CLEAR_RADIUS, CLEAR_HEIGHT, CLEAR_RADIUS);
        for (BlockPos pos : BlockPos.betweenClosed(min, max)) {
            final BlockState replacement = pos.getY() == rootPos.getY() - 1
                    ? Blocks.STONE.defaultBlockState()
                    : Blocks.AIR.defaultBlockState();
            if (level.getBlockState(pos) != replacement) level.setBlock(pos, replacement, Block.UPDATE_ALL);
        }
    }

}
