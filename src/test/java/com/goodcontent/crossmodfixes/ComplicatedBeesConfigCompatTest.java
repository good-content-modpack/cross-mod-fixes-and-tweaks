package com.goodcontent.crossmodfixes;

import com.goodcontent.crossmodfixes.compat.ComplicatedBeesConfigCompat;
import com.electronwill.nightconfig.core.CommentedConfig;
import net.minecraftforge.common.ForgeConfigSpec;
import org.junit.jupiter.api.Test;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ComplicatedBeesConfigCompatTest {
    private static final List<String> RESEARCH = List.of("research", "researchBonus");
    private static final List<String> CAP = List.of("production_cap", "productivityCap");

    private static ForgeConfigSpec spec(Number bonus) {
        var builder = new ForgeConfigSpec.Builder();
        builder.define(CAP, 50_000);
        builder.define(RESEARCH, bonus);
        return builder.build();
    }

    @Test void convertsOnlyTheComplicatedBeesResearchBonusToFloat() {
        var owner = spec(0.1F);
        var config = CommentedConfig.inMemory();
        config.set(RESEARCH, 0.2D);
        assertTrue(ComplicatedBeesConfigCompat.normalizeResearchBonus(owner, owner, config));
        owner.correct(config); // Forge corrects the missing cap independently.
        assertInstanceOf(Float.class, config.get(RESEARCH));
        assertEquals(0.2F, config.<Float>get(RESEARCH));
        assertEquals(50_000, config.<Integer>get(CAP));
        assertFalse(ComplicatedBeesConfigCompat.normalizeResearchBonus(owner, owner, config));
    }

    @Test void matchingKeysOnANonBeesDoubleSpecRetainPrecision() {
        var owner = spec(0.1F);
        var other = spec(0.1D);
        var config = CommentedConfig.inMemory();
        config.set(CAP, 50_000);
        config.set(RESEARCH, 0.223456789D);
        assertFalse(ComplicatedBeesConfigCompat.normalizeResearchBonus(other, owner, config));
        assertTrue(other.isCorrect(config));
        assertEquals(0.223456789D, config.<Double>get(RESEARCH));
    }
}
