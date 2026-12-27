package com.goodcontent.crossmodfixes.compat.tconstruct;

import net.minecraft.SharedConstants;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import slimeknights.tconstruct.library.tools.definition.ToolDefinition;
import slimeknights.tconstruct.library.tools.nbt.StatsNBT;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;
import slimeknights.tconstruct.library.tools.stat.ToolStats;

import static org.junit.jupiter.api.Assertions.*;

final class TconLoginToolWearTest {
    @BeforeAll static void registries() {
        SharedConstants.tryDetectVersion();
        try {
            Bootstrap.bootStrap();
        } catch (ExceptionInInitializerError failure) {
            for (Throwable cause = failure; cause != null; cause = cause.getCause()) {
                if (cause instanceof NoSuchMethodException && cause.getMessage() != null
                        && cause.getMessage().startsWith("net.minecraftforge.network.NetworkEvent")) return;
            }
            throw failure;
        }
    }

    @Test void nativeNormalizationWritesAConsistentDamageAndBrokenPair() {
        var rebuilt = new CompoundTag();
        rebuilt.putString("fixture-custom-data", "retain");
        rebuilt.put(ToolStack.TAG_STATS, StatsNBT.builder().set(ToolStats.DURABILITY, 24f).build().serializeToNBT());
        var tool = ToolStack.from(Items.IRON_PICKAXE, ToolDefinition.EMPTY, rebuilt);
        assertEquals(24, tool.getStats().getInt(ToolStats.DURABILITY));

        TconLoginToolSync.restoreWear(tool, 17, false);
        assertEquals(17, rebuilt.getInt(ToolStack.TAG_DAMAGE));
        assertFalse(rebuilt.getBoolean(ToolStack.TAG_BROKEN));
        TconLoginToolSync.restoreWear(tool, 80, false);
        assertEquals(24, rebuilt.getInt(ToolStack.TAG_DAMAGE));
        assertTrue(rebuilt.getBoolean(ToolStack.TAG_BROKEN));
        TconLoginToolSync.restoreWear(tool, 12, true);
        assertEquals(24, rebuilt.getInt(ToolStack.TAG_DAMAGE));
        assertTrue(rebuilt.getBoolean(ToolStack.TAG_BROKEN));
        assertEquals("retain", rebuilt.getString("fixture-custom-data"));
    }
}
