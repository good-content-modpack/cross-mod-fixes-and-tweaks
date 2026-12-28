package com.goodcontent.crossmodfixes.mixin.sleepingoverhaul;

import com.goodcontent.crossmodfixes.compat.sleeping.SleepThreadEpisodes;
import com.goodcontent.crossmodfixes.compat.sleeping.SleepDangerInterruption;
import com.goodcontent.crossmodfixes.compat.sleeping.TimelapsePacer;
import com.goodcontent.crossmodfixes.config.BcFixesConfig;
import github.cosmicdan.sleepingoverhaul.SleepingOverhaul;
import net.minecraft.server.MinecraftServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.function.BooleanSupplier;

@Mixin(MinecraftServer.class)
abstract class MinecraftServerMixin implements SleepThreadEpisodes.Owner {
    @Unique private final SleepThreadEpisodes cross_mod_fixes$episodes = new SleepThreadEpisodes();

    @Override
    public SleepThreadEpisodes cross_mod_fixes$sleepEpisodes() { return cross_mod_fixes$episodes; }

    @Inject(method = "tickServer", at = @At("HEAD"))
    private void betterContent$interruptTimelapseForImmediateDanger(BooleanSupplier hasTimeLeft, CallbackInfo ci) {
        SleepDangerInterruption.interruptIfImmediateDanger((MinecraftServer) (Object) this);
    }

    @Inject(method = "tickServer", at = @At("TAIL"))
    private void betterContent$paceSleepingOverhaulTimelapse(BooleanSupplier hasTimeLeft, CallbackInfo ci) {
        final boolean active = SleepingOverhaul.serverState != null
                && SleepingOverhaul.serverState.isTimelapseActive();
        cross_mod_fixes$episodes.update((MinecraftServer) (Object) this, active);
        TimelapsePacer.pace(
                BcFixesConfig.sleepingOverhaulPaceTimelapse() && active,
                BcFixesConfig.sleepingOverhaulTargetTicksPerSecond());
    }
}
