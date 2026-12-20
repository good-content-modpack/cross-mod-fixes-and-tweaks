package com.bettercontent.bettercompatfixes.client;

/** Only combat-first items override input. Tools keep Epic Fight's native behavior. */
public final class CombatMiningPolicy {
    public enum Route { NATIVE, COMBAT }
    public enum ItemKind { OTHER, COMBAT_FIRST }
    public enum Target { NONE, BLOCK, LIVING, NONLIVING }

    private CombatMiningPolicy() {}

    public static Route decide(boolean ready, boolean epicFightMode, ItemKind item, Target selected) {
        if (!ready || !epicFightMode || item != ItemKind.COMBAT_FIRST) return Route.NATIVE;
        // EF handles nonliving interactions before lock-on, even for combat-first items.
        return selected == Target.NONLIVING ? Route.NATIVE : Route.COMBAT;
    }
}
