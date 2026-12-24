package com.goodcontent.crossmodfixes.compat;

/** Implemented only by DH's level-dependent tint getter, not its level-free fast path. */
public interface DhTintParentContext {
    void crossmodfixes$setTintParent(Object wrappedLevel);

    static void refresh(Object getter, java.util.function.Supplier<Object> wrappedLevel) {
        if (getter instanceof DhTintParentContext context) {
            context.crossmodfixes$setTintParent(wrappedLevel.get());
        }
    }
}
