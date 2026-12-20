package com.bettercontent.bettercompatfixes.mixin.sereneseasons;

import com.bettercontent.bettercompatfixes.compat.SeasonalWeatherClock;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import sereneseasons.api.season.ISeasonState;
import sereneseasons.api.season.SeasonHelper;
import sereneseasons.init.ModConfig;
import sereneseasons.season.SeasonHandler;
import sereneseasons.season.SeasonTime;

/** Weather runs before the snow/ice dimension check. Keep the weather call, not its incidental save. */
@Pseudo
@Mixin(targets = "sereneseasons.season.RandomUpdateHandler", remap = false)
public abstract class RandomUpdateHandlerMixin {
    @WrapOperation(method = "onWorldTick", remap = false, require = 1, allow = 1,
            at = @At(value = "INVOKE", remap = false, target = "Lsereneseasons/api/season/SeasonHelper;getSeasonState(Lnet/minecraft/world/level/Level;)Lsereneseasons/api/season/ISeasonState;"))
    private static ISeasonState better_compat_fixes$readWeatherClock(Level level, Operation<ISeasonState> original) {
        if (level instanceof ServerLevel server && SeasonHelper.dataProvider != null
                && SeasonHelper.dataProvider.getClass() == SeasonHandler.class
                && SeasonalWeatherClock.useInitialSeason(server.getDataStorage(),
                        ModConfig.seasons.isDimensionWhitelisted(server.dimension()), ModConfig.seasons.startingSubSeason)) {
            return SeasonTime.ZERO;
        }
        return original.call(level);
    }
}
