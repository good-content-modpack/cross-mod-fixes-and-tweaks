package com.goodcontent.crossmodfixes.compat;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ColdSweatGraceCompatTest {
    @Test void unknownAndCompletedOnboardingNeverSuppressGrace() {
        var data = new CompoundTag();
        assertFalse(ColdSweatGraceCompat.confirmedOnboarding(data));
        data.putString("tmp.onboarding_complete", "false");
        assertFalse(ColdSweatGraceCompat.confirmedOnboarding(data));
        data.putBoolean("tmp.onboarding_complete", true);
        assertFalse(ColdSweatGraceCompat.confirmedOnboarding(data));
        data.putBoolean("tmp.onboarding_complete", false);
        assertTrue(ColdSweatGraceCompat.confirmedOnboarding(data));
    }

    @Test void anActualDeathGrantSurvivesCloneAndEndReturnIsNotADeath() {
        assertFalse(ColdSweatGraceCompat.grantsDeathGrace(true));
        assertTrue(ColdSweatGraceCompat.grantsDeathGrace(false));
        var data = new CompoundTag();
        var unrelated = new CompoundTag();
        unrelated.putString("unrelated", "keep");
        data.put(Player.PERSISTED_NBT_TAG, unrelated);
        ColdSweatGraceCompat.rememberDeathGrace(data);
        var clone = new CompoundTag();
        clone.put(Player.PERSISTED_NBT_TAG, data.getCompound(Player.PERSISTED_NBT_TAG).copy());
        clone.putBoolean("tmp.onboarding_complete", false);
        assertFalse(ColdSweatGraceCompat.confirmedOnboarding(clone));
        assertEquals("keep", clone.getCompound(Player.PERSISTED_NBT_TAG).getString("unrelated"));
    }
}
