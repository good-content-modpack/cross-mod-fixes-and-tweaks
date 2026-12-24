package com.goodcontent.crossmodfixes.nativeforgeapifixture.mixin;

import com.goodcontent.crossmodfixes.nativeforgeapifixture.ForgeApiNativeWitness;
import net.minecraftforge.event.AddPackFindersEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "net.fabricmc.fabric.impl.resource.loader.ResourceLoaderImpl", remap = false)
public abstract class FFAPIResourcePackFinderWitnessMixin {
    @Inject(method = "addPackFinders(Lnet/minecraftforge/event/AddPackFindersEvent;)V", at = @At("RETURN"), require = 1, remap = false)
    private static void betterContentNativeForgeApi$completed(AddPackFindersEvent event, CallbackInfo ci) {
        ForgeApiNativeWitness.packFinderCompleted(event, false);
    }
}
