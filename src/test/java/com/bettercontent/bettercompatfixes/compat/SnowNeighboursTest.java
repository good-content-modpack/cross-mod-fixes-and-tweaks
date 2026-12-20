package com.bettercontent.bettercompatfixes.compat;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SnowNeighboursTest {
    @BeforeAll
    static void setup() {
        PotionAcquisitionPolicyTest.bootstrapMinecraftRegistries();
    }

    @Test
    void allHorizontalMasksAndBothModesAcrossWorkers() {
        IntStream.range(0, 256).parallel().forEach(mask -> {
            Block[] around = new Block[4];
            int snow = 0, moss = 0;
            for (int i = 0; i < 4; i++) {
                around[i] = switch ((mask >> (2 * i)) & 3) {
                    case 0 -> Blocks.AIR;
                    case 1 -> Blocks.MOSS_CARPET;
                    case 2 -> Blocks.SNOW;
                    default -> i % 2 == 0 ? Blocks.SNOW_BLOCK : Blocks.POWDER_SNOW;
                };
                if (around[i] == Blocks.MOSS_CARPET) moss++;
                else if (around[i] != Blocks.AIR) snow++;
            }
            BlockAndTintGetter view = view(around);
            for (int min : new int[]{1, 2}) {
                var layers = new ArrayList<>(List.of("unknown:absent", "snow", "moss_carpet"));
                assertSame(snow >= min ? Blocks.SNOW : moss >= min ? Blocks.MOSS_CARPET : null,
                        SnowNeighbours.find(view, BlockPos.ZERO, layers, min == 2));
                java.util.Collections.reverse(layers);
                assertSame(moss >= min ? Blocks.MOSS_CARPET : snow >= min ? Blocks.SNOW : null,
                        SnowNeighbours.find(view, BlockPos.ZERO, layers, min == 2));
            }
        });
    }

    @Test
    void onlyLiteralSnowIncludesFullSnowAndPowder() {
        var view = view(new Block[]{Blocks.SNOW_BLOCK, Blocks.POWDER_SNOW, Blocks.AIR, Blocks.AIR});
        assertNull(SnowNeighbours.find(view, BlockPos.ZERO, List.of("minecraft:snow"), false));
        assertSame(Blocks.SNOW, SnowNeighbours.find(view, BlockPos.ZERO, List.of("snow"), true));
        assertNull(SnowNeighbours.find(view, BlockPos.ZERO, List.of(), false));
    }

    private static BlockAndTintGetter view(Block[] around) {
        return (BlockAndTintGetter) Proxy.newProxyInstance(SnowNeighboursTest.class.getClassLoader(),
                new Class<?>[]{BlockAndTintGetter.class}, (proxy, method, args) -> {
                    BlockPos p = (BlockPos) args[0];
                    assertEquals(0, p.getY());
                    assertEquals(1, Math.abs(p.getX()) + Math.abs(p.getZ()));
                    return around[p.getZ() < 0 ? 0 : p.getZ() > 0 ? 1 : p.getX() > 0 ? 2 : 3].defaultBlockState();
                });
    }
}
