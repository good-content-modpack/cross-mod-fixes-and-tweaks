package com.goodcontent.crossmodfixes.compat.epicfight;

import com.goodcontent.crossmodfixes.BetterContentFixes;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = BetterContentFixes.MOD_ID, value = Dist.CLIENT)
public final class StyleInventoryEntry {
    private StyleInventoryEntry() {}

    @SubscribeEvent
    public static void addButton(ScreenEvent.Init.Post event) {
        if (!(event.getScreen() instanceof AbstractContainerScreen<?> screen)
                || !StyleInventoryPolicy.accepts(screen instanceof InventoryScreen,
                    screen.getClass().getName(), ModList.get().isLoaded("epicfight"))) return;
        if (StyleInventoryPolicy.journalHost(ModList.get().isLoaded("status_journal"),
                screen instanceof InventoryScreen, screen.getClass().getName())) return;
        int left = screen.getGuiLeft();
        int top = screen.getGuiTop();
        event.addListener(Button.builder(Component.translatable("screen.cross_mod_fixes.fighting_styles"),
                button -> openStyles())
                .bounds(StyleInventoryPolicy.buttonX(left), StyleInventoryPolicy.buttonY(top), 83, 18).build());
    }

    private static void openStyles() {
        var minecraft = Minecraft.getInstance();
        var player = minecraft.player;
        if (player == null) return;
        // Curios can use a synchronized non-inventory menu. Its open container
        // must be closed on both sides before StyleScreen returns to InventoryScreen.
        if (player.containerMenu != player.inventoryMenu) player.closeContainer();
        minecraft.setScreen(new StyleScreen());
    }
}
