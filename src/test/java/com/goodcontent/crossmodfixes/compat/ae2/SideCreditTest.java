package com.goodcontent.crossmodfixes.compat.ae2;

import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SideCreditTest {
    @Test void removingOnePartRetiresOnlyItsCreditOnTheSurvivingCableHost() {
        var original = new CompoundTag();
        original.putDouble(SourcePorts.sideKey(Direction.NORTH), .75);
        original.putDouble(SourcePorts.sideKey(Direction.SOUTH), .25);
        var reloaded = original.copy();
        assertEquals(.75, reloaded.getDouble(SourcePorts.sideKey(Direction.NORTH)));
        assertTrue(SourcePorts.eraseSideCredit(reloaded, Direction.NORTH));
        assertFalse(SourcePorts.eraseSideCredit(reloaded, Direction.NORTH));
        assertEquals(0, reloaded.getDouble(SourcePorts.sideKey(Direction.NORTH)));
        assertEquals(.25, reloaded.getDouble(SourcePorts.sideKey(Direction.SOUTH)));
    }
}
