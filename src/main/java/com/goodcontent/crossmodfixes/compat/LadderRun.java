package com.goodcontent.crossmodfixes.compat;

import java.util.LinkedHashSet;
import java.util.Set;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.LevelReader;
import net.minecraft.server.level.ServerLevel;
import net.minecraftforge.fml.ModList;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.core.registries.BuiltInRegistries;

/** No stored links. A contiguous, aligned run ends at a gap or turn, never at another run's answer. */
public final class LadderRun {
    private LadderRun() {}

    record Detachment(Set<BlockPos> checked, Set<BlockPos> unsupported) {}
    private record Collapse(ServerLevel level, Direction facing, Set<BlockPos> checked, Collapse outer) {}
    private static final ThreadLocal<Collapse> COLLAPSING = new ThreadLocal<>();

    public static boolean eligible(BlockState state) {
        return state.is(Blocks.LADDER) || (state.getBlock() instanceof LadderBlock
                && BuiltInRegistries.BLOCK.getKey(state.getBlock()).getNamespace().equals("quark"));
    }

    public static boolean aligned(BlockState state, Direction facing) {
        return eligible(state) && state.getValue(LadderBlock.FACING) == facing;
    }

    public static boolean hasOtherAnchor(BlockPos start, int minY, int maxY,
                                         Predicate<BlockPos> aligned, Predicate<BlockPos> anchor) {
        for (int dy = -1; dy <= 1; dy += 2) {
            var p = start.mutable();
            while (true) {
                p.move(0, dy, 0);
                if (p.getY() < minY || p.getY() >= maxY || !aligned.test(p)) break;
                if (anchor.test(p)) return true;
            }
        }
        return false;
    }

    public static boolean anchored(LevelReader level, BlockPos pos, BlockState state) {
        var facing = state.getValue(LadderBlock.FACING);
        var back = facing.getOpposite();
        var ownWall = pos.relative(back);
        if (level.getBlockState(ownWall).isFaceSturdy(level, ownWall, facing)) return true;
        // A directly mounted rung keeps vanilla placement. But a weak regolith face is not
        // an anchor for *other* rungs when the server evaluates the load of the run.
        Predicate<BlockState> loadBearing = loadBearing(level);
        return hasOtherAnchor(pos, level.getMinBuildHeight(), level.getMaxBuildHeight(),
                p -> aligned(level.getBlockState(p), facing), rung -> {
                    var wallPos = rung.relative(back);
                    var wall = level.getBlockState(wallPos);
                    return wall.isFaceSturdy(level, wallPos, facing) && loadBearing.test(wall);
                });
    }

    private static Predicate<BlockState> loadBearing(LevelReader level) {
        return level instanceof ServerLevel server && ModList.get().isLoaded("rbp")
                ? PhysicsBacking.forLevel(server) : wall -> true;
    }

    static Detachment detached(BlockPos start, int minY, int maxY, Predicate<BlockPos> aligned,
                               Predicate<BlockPos> directlyBacked, Predicate<BlockPos> usableAnchor) {
        Set<BlockPos> checked = new LinkedHashSet<>();
        Set<BlockPos> unsupported = new LinkedHashSet<>();
        checked.add(start.immutable());
        for (int dy : new int[]{-1, 1}) {
            var p = start.mutable();
            while (true) {
                p.move(0, dy, 0);
                if (p.getY() < minY || p.getY() >= maxY || !aligned.test(p)) break;
                checked.add(p.immutable());
            }
        }
        for (var p : checked) {
            if (!directlyBacked.test(p)) unsupported.add(p);
            else if (usableAnchor.test(p)) return new Detachment(checked, Set.of());
        }
        return new Detachment(checked, unsupported);
    }

    public static boolean collapsing(ServerLevel level, BlockPos pos, Direction facing) {
        for (Collapse attempt = COLLAPSING.get(); attempt != null; attempt = attempt.outer()) {
            if (attempt.level() == level && attempt.facing() == facing && attempt.checked().contains(pos)) return true;
        }
        return false;
    }

    /** Returns true when the caller's own update should remove its unbacked rung. */
    public static boolean collapseDetached(ServerLevel level, BlockPos pos, BlockState state) {
        Direction facing = state.getValue(LadderBlock.FACING);
        if (!aligned(level.getBlockState(pos), facing)) return false;
        Direction back = facing.getOpposite();
        // Every backing block for this aligned vertical column shares one X/Z chunk.
        if (!level.hasChunkAt(pos.relative(back))) return false;
        var bearing = loadBearing(level);
        Predicate<BlockPos> directlyBacked = rung -> {
            var wall = rung.relative(back);
            return level.getBlockState(wall).isFaceSturdy(level, wall, facing);
        };
        if (directlyBacked.test(pos) && bearing.test(level.getBlockState(pos.relative(back)))) return false;
        var plan = detached(pos, level.getMinBuildHeight(), level.getMaxBuildHeight(),
                rung -> aligned(level.getBlockState(rung), facing), directlyBacked,
                rung -> bearing.test(level.getBlockState(rung.relative(back))));
        if (plan.unsupported().isEmpty()) return false;
        var previous = COLLAPSING.get();
        COLLAPSING.set(new Collapse(level, facing, plan.checked(), previous));
        try {
            for (var rung : plan.unsupported()) {
                if (!rung.equals(pos) && aligned(level.getBlockState(rung), facing) && !directlyBacked.test(rung)) {
                    level.destroyBlock(rung, true);
                }
            }
        } finally {
            if (previous == null) COLLAPSING.remove(); else COLLAPSING.set(previous);
        }
        return plan.unsupported().contains(pos) && !directlyBacked.test(pos);
    }

    // Keep the optional RBP classes out of the vanilla-only path.
    private static final class PhysicsBacking {
        static Predicate<BlockState> forLevel(ServerLevel server) {
            var handler = xbigellx.realisticphysics.RealisticPhysics.physicsManager()
                    .findPhysicsHandler(xbigellx.rbp.internal.physics.BlockPhysicsHandler.class, server).orElse(null);
            if (handler == null || !(handler.getLevel() instanceof xbigellx.rbp.internal.level.RBPLevel level)
                    || !level.physics().settings().physicsEnabled()) return wall -> true;
            var catalog = level.physics().blockDefinitions();
            return wall -> {
                var definition = catalog.get(wall);
                return definition != null && definition.physics().supportStrength() > 0;
            };
        }
    }
}
