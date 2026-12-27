package com.goodcontent.crossmodfixes.compat.ae2;

import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

final class SourceCreditTest {
    @Test void wholeUnitOfAccruedPrepaidCreditSurvivesReload() {
        var saved = new CompoundTag();
        saved.putDouble("prepaid", 0.75 + 0.625);
        assertEquals(1.375, SourcePorts.usableCredit(saved.copy().getDouble("prepaid")));
        assertEquals(1.0, SourcePorts.usableCredit(1.0));
        assertEquals(0, SourcePorts.usableCredit(Double.NaN));
        assertEquals(0, SourcePorts.usableCredit(Double.POSITIVE_INFINITY));
        assertEquals(0, SourcePorts.usableCredit(-1.0));
    }
}
