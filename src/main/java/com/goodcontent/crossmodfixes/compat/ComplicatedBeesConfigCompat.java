package com.goodcontent.crossmodfixes.compat;

import com.electronwill.nightconfig.core.CommentedConfig;
import net.minecraftforge.common.ForgeConfigSpec;

import java.util.List;

/** Normalizes the one TOML numeric type that Complicated Bees declares as a Java Float. */
public final class ComplicatedBeesConfigCompat {
    private static final List<String> RESEARCH_BONUS = List.of("research", "researchBonus");

    private ComplicatedBeesConfigCompat() {
    }

    public static boolean normalizeResearchBonus(ForgeConfigSpec validating, CommentedConfig config) {
        return normalizeResearchBonus(validating, Bees.serverSpec(), config);
    }

    public static boolean normalizeResearchBonus(ForgeConfigSpec validating, ForgeConfigSpec owner, CommentedConfig config) {
        if (owner == null || validating != owner || !(config.get(RESEARCH_BONUS) instanceof Double bonus)
                || !Float.isFinite(bonus.floatValue())) return false;
        config.set(RESEARCH_BONUS, bonus.floatValue());
        return true;
    }

    // Linked only through the optional Bees mixin's known provider profile.
    private static final class Bees {
        static ForgeConfigSpec serverSpec() { return com.accbdd.complicated_bees.config.ServerConfig.CONFIG_SPEC; }
    }
}
