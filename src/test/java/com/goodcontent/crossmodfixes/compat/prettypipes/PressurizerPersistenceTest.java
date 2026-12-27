package com.goodcontent.crossmodfixes.compat.prettypipes;

import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PressurizerPersistenceTest {
    @Test void interTickMutationThatRevertsAfterSaveStillNotifiesOwner() {
        var dirty = new AtomicInteger();
        var handler = new PressurizerAirHandler(dirty::incrementAndGet);
        var original = handler.serializeNBT();
        handler.addAir(3500);
        assertEquals(1, dirty.get());
        var autosaved = handler.serializeNBT();
        handler.addAir(-3500);
        assertEquals(2, dirty.get(), "The value from the last tick is not necessarily the saved value");
        assertEquals(original, handler.serializeNBT());
        assertNotEquals(autosaved, handler.serializeNBT());
        handler.addAir(0);
        assertEquals(2, dirty.get());
    }

    @Test void nativePressureChangesAndExternalNbtNotifyButInitialLoadDoesNot() {
        var dirty = new AtomicInteger();
        var handler = new PressurizerAirHandler(dirty::incrementAndGet);
        var tag = new CompoundTag();
        tag.putInt("Air", 1000);
        handler.loadPersisted(tag);
        assertEquals(1000, handler.getAir());
        assertEquals(0, dirty.get());
        handler.setPressure(2.0F);
        assertEquals(2000, handler.getAir());
        assertEquals(1, dirty.get());
        handler.deserializeNBT(tag);
        assertEquals(1000, handler.getAir());
        assertEquals(2, dirty.get());
        handler.deserializeNBT(tag);
        assertEquals(2, dirty.get());
    }
}
