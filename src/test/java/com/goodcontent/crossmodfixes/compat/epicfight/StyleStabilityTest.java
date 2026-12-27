package com.goodcontent.crossmodfixes.compat.epicfight;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.OnDatapackSyncEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

final class StyleStabilityTest {
    @Test void cloneMergesOnlyOwnedKeysAndCopiesUnresolvedLegacyData() {
        String selection = "cross_mod_fixes.epicfight_selected_moveset";
        String progress = "cross_mod_fixes.epicfight_moveset_hits";
        String legacy = "better_content_fixes.epicfight_style_discoveries";
        var old = new CompoundTag();
        var previous = new CompoundTag();
        var hits = new CompoundTag();
        hits.putInt("owned", 2);
        previous.put(progress, hits);
        previous.putString(selection, "selected_id");
        previous.putString("other:newer", "original");
        old.put(Player.PERSISTED_NBT_TAG, previous);
        var pending = new ListTag();
        pending.add(StringTag.valueOf("example:missing_item|TWO_HAND"));
        old.put(legacy, pending);
        old.putString("other:root", "do not copy");

        var target = new CompoundTag();
        var replacement = new CompoundTag();
        replacement.putString("other:newer", "listener update");
        target.put(Player.PERSISTED_NBT_TAG, replacement);
        StyleState.copyOwnedForClone(old, target);

        var cloned = target.getCompound(Player.PERSISTED_NBT_TAG);
        assertEquals("listener update", cloned.getString("other:newer"));
        assertEquals("selected_id", cloned.getString(selection));
        assertEquals(2, cloned.getCompound(progress).getInt("owned"));
        assertNotSame(hits, cloned.getCompound(progress));
        assertEquals(pending, target.get(legacy));
        assertNotSame(pending, target.get(legacy));
        assertFalse(target.contains("other:root"));
    }

    @Test void incompleteAlternateCannotBecomePlayableAndRecoversWhenProviderReturns() {
        var a = new ResourceLocation("test", "one");
        var b = new ResourceLocation("test", "two");
        var c = new ResourceLocation("test", "three");
        var keys = List.of(a, b, c);
        var provider = new HashMap<>(Map.of(a, "strike", b, "slash"));
        assertTrue(StyleCombat.resolveAll(keys, provider::get, value -> !value.equals("idle")).isEmpty());
        provider.put(c, "idle");
        assertTrue(StyleCombat.resolveAll(keys, provider::get, value -> !value.equals("idle")).isEmpty());
        provider.put(c, "thrust");
        assertEquals(List.of("strike", "slash", "thrust"), StyleCombat.resolveAll(keys, provider::get, value -> !value.equals("idle")));
        assertEquals(List.of(a, b, c), keys);
    }

    @Test void completedProviderReloadCanRetryMigrationBeforeTheTimeGate() throws NoSuchMethodException {
        var listener = StyleEvents.class.getDeclaredMethod("reloadCommitted", OnDatapackSyncEvent.class)
                .getAnnotation(SubscribeEvent.class);
        assertEquals(EventPriority.LOWEST, listener.priority());
        var attempt = new StyleState.MigrationAttempt(1, 4000);
        assertFalse(attempt.permits(1, 5199));
        assertTrue(attempt.permits(1, 5200));
        assertTrue(attempt.permits(2, 4001));
    }

    @Test void wireActionAdmissionAcceptsOnlyRefreshDefaultAndCanonicalIds() {
        assertTrue(new StyleNetwork.Action("request").refresh());
        assertTrue(new StyleNetwork.Action("request").valid());
        assertTrue(new StyleNetwork.Action("").valid());
        assertTrue(new StyleNetwork.Action("af16".repeat(16)).valid());
        assertFalse(new StyleNetwork.Action("AF16".repeat(16)).valid());
        assertFalse(new StyleNetwork.Action("noncanonical").valid());
    }

    @Test void refreshBurstDoesNotBlockSelectionOrAmplifyPendingWork() {
        var gate = new StyleActionGate<Object>();
        var first = new Object();
        var second = new Object();
        assertTrue(gate.begin(first, true, 0));
        assertTrue(gate.begin(second, true, 1));
        assertTrue(gate.begin(first, false, 2));
        assertFalse(gate.begin(first, false, 3));
        assertFalse(gate.begin(first, true, 4));
        gate.finish(first, false);
        assertTrue(gate.begin(first, false, 5));
        gate.finish(first, true);
        assertFalse(gate.begin(first, true, 249_999_999));
        assertTrue(gate.begin(first, true, 250_000_000));
        assertFalse(gate.begin(second, true, 900_000_000), "pending work remains bounded even after the cooldown");
    }
}
