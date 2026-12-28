package com.goodcontent.crossmodfixes.compat;

import java.util.Objects;
import java.util.function.BooleanSupplier;
import java.util.function.IntConsumer;

/** Carries one pre-removal wear invocation to the synchronous native removal result. */
public final class ConfirmedCutWear {
    private static final ThreadLocal<Attempt> ACTIVE = new ThreadLocal<>();

    private ConfirmedCutWear() {}

    public static boolean breakBlock(Object player, Object position, BooleanSupplier destroy) {
        Attempt parent = ACTIVE.get();
        ACTIVE.set(new Attempt(player, position));
        try { return destroy.getAsBoolean(); }
        finally {
            if (parent == null) ACTIVE.remove();
            else ACTIVE.set(parent);
        }
    }

    public static void mine(Object stack, Runnable mining) {
        Attempt attempt = ACTIVE.get();
        if (attempt == null) {
            mining.run();
            return;
        }
        Object previous = attempt.miningStack;
        attempt.miningStack = stack;
        try { mining.run(); }
        finally { attempt.miningStack = previous; }
    }

    public static boolean defer(Object player, Object stack, Object position, int baseWear, int cutWear,
                                IntConsumer nativeDamage) {
        Attempt attempt = ACTIVE.get();
        if (attempt == null || attempt.player != player || attempt.miningStack != stack
                || !Objects.equals(attempt.position, position) || attempt.wear != null || attempt.finished) return false;
        attempt.wear = removed -> nativeDamage.accept(removed ? cutWear : baseWear);
        return true;
    }

    public static void removed(Object position, boolean removed) {
        Attempt attempt = ACTIVE.get();
        if (attempt == null || !Objects.equals(attempt.position, position) || attempt.finished) return;
        attempt.finished = true;
        if (attempt.wear != null) attempt.wear.accept(removed);
    }

    private static final class Attempt {
        private final Object player;
        private final Object position;
        private Object miningStack;
        private java.util.function.Consumer<Boolean> wear;
        private boolean finished;

        Attempt(Object player, Object position) {
            this.player = player;
            this.position = position;
        }
    }
}
