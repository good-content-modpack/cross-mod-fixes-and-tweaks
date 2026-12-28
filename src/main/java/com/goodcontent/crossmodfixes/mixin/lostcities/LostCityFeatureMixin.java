package com.goodcontent.crossmodfixes.mixin.lostcities;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.goodcontent.crossmodfixes.compat.LostCitiesC2meDhSerialization;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(targets = "mcjty.lostcities.worldgen.LostCityFeature", remap = false)
public abstract class LostCityFeatureMixin {
    @WrapMethod(method = {"place", "m_142674_"}, remap = false, require = 1, allow = 1)
    private boolean cross_mod_fixes$serializeLostCityFeaturePlacement(
            final FeaturePlaceContext<NoneFeatureConfiguration> context,
            final Operation<Boolean> original) {
        return LostCitiesC2meDhSerialization.withGenerationLifetime(context.level(), () -> {
            if (LostCitiesC2meDhSerialization.shouldSerialize(context.level())) {
                return LostCitiesC2meDhSerialization.callSerialized(() -> original.call(context));
            }
            return original.call(context);
        });
    }
}
