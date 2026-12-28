package com.goodcontent.crossmodfixes.compat.epicfight;

import static org.junit.jupiter.api.Assertions.*;
import static com.goodcontent.crossmodfixes.compat.epicfight.StyleScreenLayout.*;
import org.junit.jupiter.api.Test;

class StyleScreenLayoutTest {
    @Test void shortPanelDoesNotDrawOrHitAnyRowsInTheFooter() {
        assertEquals(4, visibleRows(208));
        assertTrue(LIST_Y + visibleRows(208) * ROW_HEIGHT <= footer(208));
        assertEquals(5, visibleRows(244));
        assertEquals(0, visibleRows(122));
    }

    @Test void wrappedHintReducesRowsAndWheelOnlyControlsOverflowWithinAttackRegion() {
        int shortText = attackStart(18), longText = attackStart(45);
        assertEquals(27, longText - shortText);
        assertTrue(visibleAttacks(208, longText) < visibleAttacks(208, shortText));
        assertTrue(scrollAttacks(160, 100, 150, 90, 135, 50, 7, 4));
        assertFalse(scrollAttacks(160, 100, 150, 90, 135, 50, 4, 4));
        assertFalse(scrollAttacks(160, 141, 150, 90, 135, 50, 7, 4));
        assertFalse(scrollAttacks(290, 100, 150, 90, 135, 50, 7, 4));
    }

    @Test void incomingSnapshotFocusesSavedSelectionButPreservesValidClick() {
        var present = java.util.Set.of("saved", "browsing");
        assertEquals("saved", focus("", "saved", present::contains));
        assertEquals("saved", focus("removed", "saved", present::contains));
        assertEquals("browsing", focus("browsing", "saved", present::contains));
        assertEquals("", focus("", "unavailable", present::contains));
    }

    @Test void matchingLeaderDoesNotAuthorizeASwappedSecondaryStrike() {
        Object leader = new Object(), capturedSecondary = new Object(), replacement = new Object();
        assertTrue(StyleDiscovery.strikingSetupMatches(true, capturedSecondary, leader, leader, capturedSecondary));
        assertFalse(StyleDiscovery.strikingSetupMatches(true, replacement, leader, leader, capturedSecondary));
        assertTrue(StyleDiscovery.strikingSetupMatches(false, leader, replacement, leader, capturedSecondary));
    }

    @Test void observedAndRestoredFormsShareThePersistentMotionLimit() {
        assertTrue(StyleCatalogue.validMotionCount(32));
        assertFalse(StyleCatalogue.validMotionCount(33));
        var motions = java.util.Collections.nCopies(33, net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("test", "strike"));
        assertTrue(StyleCombat.resolveAll(motions, id -> { throw new AssertionError("oversize form was resolved"); }, id -> true).isEmpty());
    }
}
