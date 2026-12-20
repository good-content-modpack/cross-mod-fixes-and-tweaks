package com.bettercontent.bettercompatfixes.compat;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/** BetterGrassify 1.4.4: only scratch space and registry entries survive a lookup, never a world or its states. */
public final class SnowNeighbours {
    private static final ThreadLocal<SnowNeighbours> LOCAL = ThreadLocal.withInitial(SnowNeighbours::new);
    private final BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
    private List<String> names = List.of();
    private Block[] layers = new Block[0];

    private SnowNeighbours() {}

    private boolean matches(List<String> configured) {
        if (names.size() != configured.size()) return false;
        for (int i = 0; i < names.size(); i++) {
            if (!names.get(i).equals(configured.get(i))) return false;
        }
        return true;
    }

    private void refresh(List<String> configured) {
        // Snapshot contents so edits to the same config list also invalidate this worker's cache.
        List<String> snapshot = List.copyOf(configured);
        Block[] resolved = new Block[snapshot.size()];
        for (int i = 0; i < resolved.length; i++) {
            var id = ResourceLocation.tryParse(snapshot.get(i));
            if (id != null) resolved[i] = BuiltInRegistries.BLOCK.getOptional(id).orElse(null);
        }
        layers = resolved;
        names = snapshot;
    }

    public static Block find(BlockAndTintGetter view, BlockPos pos, List<String> configured, boolean lambda) {
        SnowNeighbours local = LOCAL.get();
        if (!local.matches(configured)) local.refresh(configured);
        if (local.layers.length == 0) return null;
        int x = pos.getX(), y = pos.getY(), z = pos.getZ();
        var cursor = local.cursor;
        Block north = view.getBlockState(cursor.set(x, y, z - 1)).getBlock();
        Block south = view.getBlockState(cursor.set(x, y, z + 1)).getBlock();
        Block east = view.getBlockState(cursor.set(x + 1, y, z)).getBlock();
        Block west = view.getBlockState(cursor.set(x - 1, y, z)).getBlock();
        for (int i = 0; i < local.layers.length; i++) {
            Block layer = local.layers[i];
            if (layer == null) continue;
            boolean snow = "snow".equals(local.names.get(i));
            int hits = hit(north, layer, snow) + hit(south, layer, snow)
                    + hit(east, layer, snow) + hit(west, layer, snow);
            // OPTIFINE accepts any side; LAMBDA accepts any pair, including opposite sides.
            if (hits >= (lambda ? 2 : 1)) return layer;
        }
        return null;
    }

    private static int hit(Block block, Block layer, boolean snow) {
        return block == layer || (snow && (block == Blocks.SNOW_BLOCK || block == Blocks.POWDER_SNOW)) ? 1 : 0;
    }
}
