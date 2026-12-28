package com.goodcontent.crossmodfixes.mixin.lostcities;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.goodcontent.crossmodfixes.compat.LostCitiesC2meDhSerialization;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(ChunkGenerator.class)
public abstract class ChunkGeneratorMixin {
    @WrapMethod(method = {"applyBiomeDecoration", "m_213609_"}, remap = false, require = 1, allow = 1)
    private void cross_mod_fixes$serializeLostCityBiomeDecoration(
            final WorldGenLevel level,
            final ChunkAccess chunk,
            final StructureManager structureManager,
            final Operation<Void> original) {
        LostCitiesC2meDhSerialization.withGenerationLifetime(level, () -> {
            if (LostCitiesC2meDhSerialization.shouldSerialize(level)) {
                LostCitiesC2meDhSerialization.runSerialized(() -> original.call(level, chunk, structureManager));
            } else {
                original.call(level, chunk, structureManager);
            }
            return null;
        });
    }
}
