package com.goodcontent.crossmodfixes.api;

import com.goodcontent.crossmodfixes.api.event.MobOffspringAdmissionEvent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraftforge.common.MinecraftForge;

import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

/** Immediate causal scopes, including unowned actors which must mask an enclosing owned attacker. */
public final class CausalMobSpawns {
    private static final ActorScopes<Entity> ACTOR = new ActorScopes<>();
    private CausalMobSpawns() {}

    /** Internal control flow between the conversion injection and its enclosing native call. */
    public static final class ConversionRejected extends RuntimeException {
        public ConversionRejected() { super(null, null, false, false); }
    }

    public static Entity actor() { return ACTOR.current(); }

    public static <T> T as(Entity actor, Supplier<T> action) { return ACTOR.call(actor, action); }

    public static void runAs(Entity actor, Runnable action) {
        as(actor, () -> { action.run(); return null; });
    }

    /** Wrap the real insertion result, not merely EntityJoinLevelEvent's preliminary admission. */
    public static boolean insert(Entity child, BooleanSupplier insertion) {
        Entity parent = actor();
        if (parent == null || parent == child || child.level().isClientSide()) return insertion.getAsBoolean();
        // A projectile or other non-mob may synchronously produce join callbacks of its own.
        // Preserve that causal boundary without publishing a non-mob admission event.
        if (!(child instanceof Mob mob)) return as(child, insertion::getAsBoolean);
        MobOffspringAdmissionEvent event = new MobOffspringAdmissionEvent(parent, mob);
        return completeInsertion(() -> !MinecraftForge.EVENT_BUS.post(event) && as(child, insertion::getAsBoolean), event);
    }

    static boolean completeInsertion(BooleanSupplier attempt, MobOffspringAdmissionEvent event) {
        boolean inserted = false;
        Throwable primary = null;
        try {
            inserted = attempt.getAsBoolean();
            return inserted;
        } catch (RuntimeException | Error failure) {
            primary = failure;
            throw failure;
        } finally {
            try { event.complete(inserted); }
            catch (RuntimeException | Error completionFailure) {
                if (primary == null) throw completionFailure;
                if (completionFailure != primary) primary.addSuppressed(completionFailure);
            }
        }
    }
}
