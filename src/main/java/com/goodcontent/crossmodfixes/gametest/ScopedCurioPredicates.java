package com.goodcontent.crossmodfixes.gametest;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Predicate;
import net.minecraft.resources.ResourceLocation;
import top.theillusivec4.curios.api.SlotResult;
import top.theillusivec4.curios.mixin.CuriosImplMixinHooks;

/** Fixture-only ownership of temporary keys; Curios's public map is an immutable snapshot. */
final class ScopedCurioPredicates implements AutoCloseable {
    private final Map<ResourceLocation, Predicate<SlotResult>> registry;
    private final Map<ResourceLocation, Predicate<SlotResult>> installed = new LinkedHashMap<>();

    ScopedCurioPredicates(Map<ResourceLocation, Predicate<SlotResult>> registry) { this.registry = registry; }

    @SuppressWarnings("unchecked")
    static ScopedCurioPredicates open() throws ReflectiveOperationException {
        var field = CuriosImplMixinHooks.class.getDeclaredField("SLOT_RESULT_PREDICATES");
        if (!field.trySetAccessible()) throw new IllegalAccessException("Pinned Curios fixture registry is not accessible");
        return new ScopedCurioPredicates((Map<ResourceLocation, Predicate<SlotResult>>) field.get(null));
    }

    void add(ResourceLocation key, Predicate<SlotResult> predicate) {
        if (registry.putIfAbsent(key, predicate) != null) throw new IllegalStateException("Curio predicate is already owned: " + key);
        installed.put(key, predicate);
    }

    @Override public void close() {
        installed.forEach(registry::remove);
        installed.clear();
    }
}
