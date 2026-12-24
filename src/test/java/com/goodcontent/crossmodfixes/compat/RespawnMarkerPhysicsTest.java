package com.goodcontent.crossmodfixes.compat;

import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class RespawnMarkerPhysicsTest {
    @Test
    void onlyExactMarkerIdentityIsExcluded() {
        assertTrue(RespawnMarkerPhysics.isExcludedId(new ResourceLocation("scout_your_spawn", "respawn_marker")));
        assertFalse(RespawnMarkerPhysics.isExcludedId(new ResourceLocation("minecraft", "crying_obsidian")));
        assertFalse(RespawnMarkerPhysics.isExcludedId(new ResourceLocation("minecraft", "respawn_marker")));
        assertFalse(RespawnMarkerPhysics.isExcludedId(new ResourceLocation("scout_your_spawn", "other_marker")));
        assertFalse(RespawnMarkerPhysics.isExcludedId(null));
    }
}
