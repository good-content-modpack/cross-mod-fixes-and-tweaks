package com.goodcontent.crossmodfixes.compat;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

/** Resolve the optional field only when enabled and never link a shadow into another provider version. */
public final class DynamicTreesSeasonContexts {
    private static final ClassValue<Optional<Field>> CONTEXTS = new ClassValue<>() {
        @Override protected Optional<Field> computeValue(Class<?> type) {
            try {
                Field field = type.getDeclaredField("seasonContextMap");
                return field.getType() == Map.class && !Modifier.isStatic(field.getModifiers())
                        && Modifier.isFinal(field.getModifiers()) && field.trySetAccessible()
                        ? Optional.of(field) : Optional.empty();
            } catch (NoSuchFieldException | SecurityException unsupported) {
                return Optional.empty();
            }
        }
    };

    private DynamicTreesSeasonContexts() {}

    public static boolean install(Object owner, Class<?> declaringClass, boolean enabled) {
        if (!enabled) return false;
        var field = CONTEXTS.get(declaringClass).orElse(null);
        if (field == null) return false;
        try {
            if (!(field.get(owner) instanceof Map<?, ?> original) || original instanceof ConcurrentMap<?, ?>) return false;
            field.set(owner, new ConcurrentHashMap<>(original));
            return true;
        } catch (IllegalAccessException | IllegalArgumentException | NullPointerException unsupported) {
            return false;
        }
    }
}
