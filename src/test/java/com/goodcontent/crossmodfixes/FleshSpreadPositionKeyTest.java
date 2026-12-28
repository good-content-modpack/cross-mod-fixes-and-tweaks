package com.goodcontent.crossmodfixes;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.goodcontent.crossmodfixes.compat.FleshSpreadPositionKey;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

final class FleshSpreadPositionKeyTest {
    @Test
    void savedDataMixinRunsOnDedicatedServers() throws IOException {
        final JsonObject config = JsonParser.parseReader(Files.newBufferedReader(
                Path.of("src/main/resources/cross_mod_fixes.mixins.json"))).getAsJsonObject();
        assertTrue(config.getAsJsonArray("mixins").toString().contains("thefleshthathates.FleshBlockSpreadMixin"));
        assertFalse(config.getAsJsonArray("client").toString().contains("thefleshthathates.FleshBlockSpreadMixin"));
    }

    @Test
    void restoresPrintedKeysFromExistingWorldsAndWritesPackedKeys() {
        final BlockPos position = new BlockPos(99966, 66, 100141);
        assertEquals(position.asLong(), FleshSpreadPositionKey.decode(position.toString()));
        assertEquals(position.asLong(), FleshSpreadPositionKey.decode(FleshSpreadPositionKey.encode(position)));
    }

    @Test
    void rejectsLegacyAliasesOutsideThePackedCoordinateRange() {
        for (var position : java.util.List.of(new BlockPos(0, 4096, 0), new BlockPos(33_554_432, 0, 0),
                new BlockPos(0, 0, -33_554_433))) {
            assertThrows(NumberFormatException.class, () -> FleshSpreadPositionKey.decode(position.toString()));
        }
        assertEquals(0, FleshSpreadPositionKey.decode("BlockPos{x=0, y=0, z=0}"));
        var edge = new BlockPos(33_554_431, -2048, -33_554_432);
        assertEquals(edge.asLong(), FleshSpreadPositionKey.decode(edge.toString()));
    }

    @Test
    void rejectsUnrecognizedKeys() {
        assertThrows(NumberFormatException.class, () -> FleshSpreadPositionKey.decode("BlockPos{x=1, y=2}"));
    }
}
