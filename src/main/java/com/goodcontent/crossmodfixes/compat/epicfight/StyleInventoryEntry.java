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
    private static final java.util.Map<AbstractContainerScreen<?>, Button> BUTTONS = new java.util.WeakHashMap<>();
    private StyleInventoryEntry() {}

    @SubscribeEvent
    public static void addButton(ScreenEvent.Init.Post event) {
        if (!(event.getScreen() instanceof AbstractContainerScreen<?> screen)
                || !StyleInventoryPolicy.accepts(screen instanceof InventoryScreen,
                    screen.getClass().getName(), ModList.get().isLoaded("epicfight"))) return;
        if (StyleInventoryPolicy.journalHost(ModList.get().isLoaded("status_journal"),
                screen instanceof InventoryScreen, screen.getClass().getName())) return;
        Button styles = Button.builder(Component.translatable("screen.cross_mod_fixes.fighting_styles"),
                button -> openStyles()).bounds(0, 0, 83, 18).build();
        BUTTONS.put(screen, styles);
        followOrigin(screen);
        event.addListener(styles);
    }

    @SubscribeEvent public static void beforeRender(ScreenEvent.Render.Pre event) {
        if (event.getScreen() instanceof AbstractContainerScreen<?> screen) followOrigin(screen);
    }

    @SubscribeEvent public static void beforeClick(ScreenEvent.MouseButtonPressed.Pre event) {
        if (event.getScreen() instanceof AbstractContainerScreen<?> screen) followOrigin(screen);
    }

    private static void followOrigin(AbstractContainerScreen<?> screen) {
        var button = BUTTONS.get(screen);
        if (button == null) return;
        button.setX(StyleInventoryPolicy.buttonX(screen.getGuiLeft()));
        button.setY(StyleInventoryPolicy.buttonY(screen.getGuiTop()));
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
