package com.goodcontent.crossmodfixes.mixin.minecraft;

import com.goodcontent.crossmodfixes.config.BcFixesConfig;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import java.util.List;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraftforge.client.gui.CreativeTabsScreenPage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = CreativeTabsScreenPage.class, remap = false)
public abstract class CreativeTabsScreenPageMixin {
    // Forge appends its fixed tabs after pagination. Keep the layout list intact for column calculations.
    @ModifyReturnValue(method = "getVisibleTabs", at = @At("RETURN"), require = 1)
    private List<CreativeModeTab> crossModFixes$hideSearch(List<CreativeModeTab> tabs) {
        if (!BcFixesConfig.hideCreativeInventorySearchTab()) {
            return tabs;
        }
        CreativeModeTab search = CreativeModeTabs.searchTab();
        return tabs.stream().filter(tab -> tab != search).toList();
    }
}
