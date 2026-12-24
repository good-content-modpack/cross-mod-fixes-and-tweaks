package com.goodcontent.crossmodfixes.compat;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;

/** Shared natural and modded terrain that death worms can navigate and burrow through. */
public final class DeathWormTerrain {
    public static final TagKey<Block> BURROWABLE = TagKey.create(Registries.BLOCK,
        new ResourceLocation("cross_mod_fixes", "death_worm_burrowable"));
    private DeathWormTerrain() {}
}
