package com.goodcontent.crossmodfixes.mixin.quark;

import com.goodcontent.crossmodfixes.client.quark.NativeSortRouting;
import com.google.common.collect.Multimap;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.gui.screens.Screen;
import java.util.Collection;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.violetmoon.quark.base.client.handler.InventoryButtonHandler;
import org.violetmoon.quark.base.client.handler.InventoryButtonHandler.ButtonTargetType;
import org.violetmoon.zeta.client.event.play.ZScreen;

@Mixin(value = InventoryButtonHandler.class, remap = false)
public abstract class InventoryButtonHandlerMixin {
    @Shadow @Final private static Multimap<ButtonTargetType, ?> providers;

    @WrapOperation(method = "mouseInputEvent", at = @At(value = "INVOKE", target =
            "Lorg/violetmoon/quark/base/client/handler/InventoryButtonHandler;forGui(Lnet/minecraft/client/gui/screens/Screen;)Ljava/util/Collection;"),
            require = 1, allow = 1)
    private static Collection<?> bc$singleNativeMiddleSort(Screen screen, Operation<Collection<?>> original,
            ZScreen.MouseButtonPressed.Pre event) {
        Collection<?> nativeProviders = original.call(screen);
        if (event.getButton() != 2 || !NativeSortRouting.ownsMiddleBinding(providers)) return nativeProviders;
        NativeSortRouting.route(event, providers);
        // Leave unrelated Quark actions in its native dispatcher (including the same key).
        return nativeProviders.stream().filter(provider -> !NativeSortRouting.isMiddleSort(provider)).toList();
    }
}
