package com.goodcontent.crossmodfixes.compat.epicfight;

import java.util.LinkedHashSet;
import java.util.Set;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.capabilities.entitypatch.player.ServerPlayerPatch;

/** Server-owned unlocks and one character-wide selection. */
public final class StyleState {
    private static final String HITS = "cross_mod_fixes.epicfight_moveset_hits";
    private static final String LEARNED = "cross_mod_fixes.epicfight_learned_movesets";
    private static final String SELECTED = "cross_mod_fixes.epicfight_selected_moveset";
    private static final String KNOWN_ENTRIES = "cross_mod_fixes.epicfight_known_moveset_entries";
    private static final String LEGACY = "cross_mod_fixes.epicfight_style_discoveries";
    private static final String LEGACY_PACK_NAME = "better_content_fixes.epicfight_style_discoveries";
    private static final String MIGRATED_ENTRIES = "cross_mod_fixes.epicfight_movesets_migrated_entries";
    private static final java.util.Map<ServerPlayer, MigrationAttempt> MIGRATION_ATTEMPTS = new java.util.WeakHashMap<>();
    private static final java.util.Map<ServerPlayer, Long> RESTORED_GENERATIONS = new java.util.WeakHashMap<>();
    private static final java.util.List<String> STYLE_PERSISTED = java.util.List.of(HITS, LEARNED, SELECTED, KNOWN_ENTRIES, MIGRATED_ENTRIES);
    record MigrationAttempt(long generation, int tick) {
        boolean permits(long currentGeneration, int currentTick) {
            return generation != currentGeneration || (long) currentTick - tick >= 1_200 || currentTick < tick;
        }
    }

    private StyleState() {}

    private static CompoundTag persisted(ServerPlayer player) {
        return player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
    }

    private static void save(ServerPlayer player, CompoundTag data) {
        player.getPersistentData().put(Player.PERSISTED_NBT_TAG, data);
    }

    public static Set<String> learned(ServerPlayer player, ServerPlayerPatch patch) {
        var list = migrated(player, patch).getList(LEARNED, Tag.TAG_STRING);
        var result = new LinkedHashSet<String>();
        for (int i = 0; i < list.size(); i++) result.add(list.getString(i));
        return result;
    }

    static boolean hasLearned(ServerPlayer player, ServerPlayerPatch patch, String id) {
        return hasLearned(migrated(player, patch), id);
    }

    private static boolean hasLearned(CompoundTag data, String id) {
        return data.getList(LEARNED, Tag.TAG_STRING).contains(StringTag.valueOf(id));
    }

    public static String selected(ServerPlayer player, ServerPlayerPatch patch) {
        var entry = selectedEntry(player, patch);
        return entry == null || StyleCombat.playable(entry).isEmpty() ? "" : entry.id();
    }

    static StyleCatalogue.Entry selectedEntry(ServerPlayer player, ServerPlayerPatch patch) {
        var data = migrated(player, patch);
        String id = data.getString(SELECTED);
        return id.isEmpty() || !hasLearned(data, id) ? null : entry(player, patch, id);
    }

    private static StyleCatalogue.Entry entry(ServerPlayer player, ServerPlayerPatch patch, String id) {
        var current = StyleCatalogue.get(patch, id);
        if (current != null) return current;
        var saved = decodeEntry(id, persisted(player).getCompound(KNOWN_ENTRIES).getCompound(id));
        if (saved == null) return null;
        StyleCatalogue.restore(patch, saved);
        return StyleCatalogue.get(patch, id);
    }

    public static boolean learn(ServerPlayer player, ServerPlayerPatch patch, StyleCatalogue.Entry entry) {
        var known = learned(player, patch);
        saveEntry(player, entry);
        if (!known.add(entry.id())) return false;
        writeLearned(player, persisted(player), known);
        return true;
    }

    static java.util.List<StyleProgress> progress(ServerPlayer player, StyleCatalogue.Entry entry) {
        var hits = persisted(player).getCompound(HITS).getCompound(entry.id());
        return hits.isEmpty() ? java.util.List.of() : StyleProgress.checklist(entry.animations(), hits);
    }

    static boolean recordHit(ServerPlayer player, StyleCatalogue.Entry entry, ResourceLocation motion) {
        var data = persisted(player);
        var styles = data.getCompound(HITS);
        var hits = styles.getCompound(entry.id());
        if (!StyleProgress.record(hits, entry.animations(), motion)) return false;
        styles.put(entry.id(), hits);
        data.put(HITS, styles);
        save(player, data);
        saveEntry(player, entry);
        return true;
    }

    private static void saveEntry(ServerPlayer player, StyleCatalogue.Entry entry) {
        var data = persisted(player);
        var entries = data.getCompound(KNOWN_ENTRIES);
        entries.put(entry.id(), encodeEntry(entry));
        data.put(KNOWN_ENTRIES, entries);
        save(player, data);
    }

    static void restoreEntries(ServerPlayer player, ServerPlayerPatch patch) {
        long generation = StyleCatalogue.generation();
        if (RESTORED_GENERATIONS.getOrDefault(player, -1L) == generation) return;
        var entries = persisted(player).getCompound(KNOWN_ENTRIES);
        for (var id : entries.getAllKeys()) {
            var entry = decodeEntry(id, entries.getCompound(id));
            if (entry != null) StyleCatalogue.restore(patch, entry);
        }
        RESTORED_GENERATIONS.put(player, generation);
    }

    static CompoundTag encodeEntry(StyleCatalogue.Entry entry) {
        var data = new CompoundTag();
        data.putString("name", entry.name());
        var motions = new ListTag();
        for (var animation : entry.animations()) motions.add(StringTag.valueOf(animation.toString()));
        data.put("animations", motions);
        var sources = new ListTag();
        for (var source : entry.sources()) sources.add(StringTag.valueOf(source.toString()));
        data.put("sources", sources);
        return data;
    }

    static StyleCatalogue.Entry decodeEntry(String id, CompoundTag data) {
        var motions = data.getList("animations", Tag.TAG_STRING);
        if (!StyleCatalogue.validMotionCount(motions.size())) return null;
        var animations = new java.util.ArrayList<ResourceLocation>(motions.size());
        for (int index = 0; index < motions.size(); index++) {
            var key = ResourceLocation.tryParse(motions.getString(index));
            if (key == null) return null;
            animations.add(key);
        }
        if (!StyleCatalogue.idFor(animations).equals(id)) return null;
        var sources = new LinkedHashSet<ResourceLocation>();
        var storedSources = data.getList("sources", Tag.TAG_STRING);
        for (int index = 0; index < storedSources.size(); index++) {
            var source = ResourceLocation.tryParse(storedSources.getString(index));
            if (source != null) sources.add(source);
        }
        return new StyleCatalogue.Entry(id, data.getString("name"),
                java.util.List.copyOf(animations), java.util.Collections.unmodifiableSet(sources));
    }

    public static boolean select(ServerPlayer player, ServerPlayerPatch patch, String id) {
        if (id == null || id.length() > 64) return false;
        var data = migrated(player, patch);
        if (id.equals(data.getString(SELECTED))) return false;
        if (!id.isEmpty() && (!hasLearned(data, id) || StyleCombat.playable(entry(player, patch, id)).isEmpty())) return false;
        data.putString(SELECTED, id);
        save(player, data);
        return true;
    }

    static void copyOwnedForClone(CompoundTag source, CompoundTag target) {
        var sourcePersisted = source.getCompound(Player.PERSISTED_NBT_TAG);
        var targetPersisted = target.getCompound(Player.PERSISTED_NBT_TAG);
        for (String key : STYLE_PERSISTED) copy(sourcePersisted, targetPersisted, key);
        if (!targetPersisted.isEmpty()) target.put(Player.PERSISTED_NBT_TAG, targetPersisted);
        copy(source, target, LEGACY);
        copy(source, target, LEGACY_PACK_NAME);
    }

    private static void copy(CompoundTag source, CompoundTag target, String key) {
        Tag value = source.get(key);
        if (value != null) target.put(key, value.copy());
    }

    private static void writeLearned(ServerPlayer player, CompoundTag data, Set<String> known) {
        var list = new ListTag();
        for (var id : known) list.add(StringTag.valueOf(id));
        data.put(LEARNED, list);
        save(player, data);
    }

    record LegacyDiscovery(ResourceLocation item, String style) {
        static LegacyDiscovery parse(String raw) {
            int split = raw.indexOf('|');
            if (split <= 0 || split == raw.length() - 1 || raw.indexOf('|', split + 1) >= 0) return null;
            var item = ResourceLocation.tryParse(raw.substring(0, split));
            var style = raw.substring(split + 1);
            return item == null || style.isBlank() ? null : new LegacyDiscovery(item, style);
        }
    }

    private static CompoundTag migrated(ServerPlayer player, ServerPlayerPatch patch) {
        var data = persisted(player);
        var playerData = player.getPersistentData();
        var primary = playerData.getList(LEGACY, Tag.TAG_STRING);
        var originalName = playerData.getList(LEGACY_PACK_NAME, Tag.TAG_STRING);
        if (primary.isEmpty() && originalName.isEmpty()) return data;
        int now = player.server.getTickCount();
        long generation = StyleCatalogue.generation();
        var last = MIGRATION_ATTEMPTS.get(player);
        if (last != null && !last.permits(generation, now)) return data;
        MIGRATION_ATTEMPTS.put(player, new MigrationAttempt(generation, now));

        var repaired = data.getList(MIGRATED_ENTRIES, Tag.TAG_STRING);
        var entries = data.getCompound(KNOWN_ENTRIES);
        var known = new LinkedHashSet<String>();
        var oldNew = data.getList(LEARNED, Tag.TAG_STRING);
        for (int i = 0; i < oldNew.size(); i++) known.add(oldNew.getString(i));
        boolean changed = false;
        for (var legacy : java.util.List.of(primary, originalName)) {
            for (int i = 0; i < legacy.size(); i++) {
                String raw = legacy.getString(i);
                var marker = StringTag.valueOf(raw);
                if (repaired.contains(marker)) continue;
                var key = LegacyDiscovery.parse(raw);
                if (key == null || !ForgeRegistries.ITEMS.containsKey(key.item())) continue;
                var item = ForgeRegistries.ITEMS.getValue(key.item());
                if (item == null) continue;
                var capability = EpicFightCapabilities.getItemStackCapability(new ItemStack(item));
                var entry = StyleCatalogue.observeLegacyVariant(patch, key.item(), capability, key.style());
                if (entry == null) continue; // Retain unresolved source data; never grant a default style by guessing.
                known.add(entry.id());
                entries.put(entry.id(), encodeEntry(entry));
                repaired.add(marker);
                changed = true;
            }
        }
        if (changed) {
            data.put(KNOWN_ENTRIES, entries);
            data.put(MIGRATED_ENTRIES, repaired);
            writeLearned(player, data, known);
        }
        return data;
    }
}
