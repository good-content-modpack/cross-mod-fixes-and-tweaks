package com.goodcontent.crossmodfixes.client;

import com.goodcontent.crossmodfixes.config.BcFixesConfig;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.KeyMapping;
import net.minecraft.world.level.GameType;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.ModList;
import org.lwjgl.glfw.GLFW;

/**
 * Toggles the vanilla sneak mapping instead of replacing player movement. This preserves
 * crawling, combat movement, and vehicle input ownership in their respective mods.
 */
@Mod.EventBusSubscriber(value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class ToggleSneakHandler {
    private static final LandCrouchLatch LATCH = new LandCrouchLatch();
    private static boolean wasSurvival;
    private static boolean wasCustomOwner;

    private ToggleSneakHandler() {}

    public interface RawShift {
        void crossModFixes$writeCrouchState(boolean down);
    }

    public static boolean containsCustomLatch(Minecraft minecraft) {
        return minecraft.player != null && minecraft.gameMode != null
                && minecraft.gameMode.getPlayerMode() == GameType.SURVIVAL && BcFixesConfig.toggleSneak();
    }

    public static boolean holdAfterWater(boolean vanillaLandToggle, boolean customLandToggle, boolean physicallyDown) {
        return !vanillaLandToggle && !customLandToggle && physicallyDown;
    }

    private static void writeCrouch(KeyMapping sneak, boolean down) {
        if (sneak instanceof RawShift raw) raw.crossModFixes$writeCrouchState(down);
        else sneak.setDown(down);
    }

    @SubscribeEvent
    public static void onClientTick(final TickEvent.ClientTickEvent event) {
        final Minecraft minecraft = Minecraft.getInstance();
        if (event.phase == TickEvent.Phase.START) {
            if (LATCH.latched() && minecraft.player != null && minecraft.screen == null
                    && (minecraft.options.keyJump.isDown() || minecraft.options.keySprint.isDown()
                        || minecraft.player.isSprinting() || minecraft.player.isInWaterOrBubble())) {
                LATCH.clearLatch();
                writeCrouch(minecraft.options.keyShift, false);
            }
            return;
        }
        if (event.phase != TickEvent.Phase.END) return;

        final boolean survival = minecraft.player != null && minecraft.gameMode != null
                && minecraft.gameMode.getPlayerMode() == GameType.SURVIVAL;
        if (!survival) {
            LATCH.seed(false);
            if (wasSurvival) {
                KeyMapping sneak = minecraft.options.keyShift;
                writeCrouch(sneak, minecraft.player != null && minecraft.screen == null
                        && physicalKeyDown(minecraft, sneak.getKey()));
            }
            wasSurvival = false;
            wasCustomOwner = false;
            notifyDynamicHudCancel();
            return;
        }
        wasSurvival = true;

        final KeyMapping sneak = minecraft.options.keyShift;
        final boolean physicalKeyDown = minecraft.screen == null && physicalKeyDown(minecraft, sneak.getKey());
        final boolean water = minecraft.player.isInWaterOrBubble();
        final boolean customOwner = BcFixesConfig.toggleSneak();
        if (customOwner != wasCustomOwner) {
            LATCH.seed(physicalKeyDown);
            // Never hand a synthetic down state to a newly selected native toggle.
            writeCrouch(sneak, water ? physicalKeyDown
                    : holdAfterWater(minecraft.options.toggleCrouch().get(), customOwner, physicalKeyDown));
            wasCustomOwner = customOwner;
        }
        if (minecraft.screen != null) {
            notifyDynamicHudCancel();
            return;
        }
        notifyDynamicHud(physicalKeyDown);
        if (!customOwner) return;

        // Water uses hold-to-descend. Seed the edge detector, but never latch while underwater.
        if (water) {
            LATCH.seed(physicalKeyDown);
            writeCrouch(sneak, physicalKeyDown);
            return;
        }
        final boolean movementClearsLatch = minecraft.player.isPassenger() || minecraft.options.keyJump.isDown()
                || minecraft.options.keySprint.isDown() || minecraft.player.isSprinting();
        writeCrouch(sneak, LATCH.update(physicalKeyDown, movementClearsLatch));
    }

    public static boolean physicalKeyDown(final Minecraft minecraft, final InputConstants.Key key) {
        if (key.getType() == InputConstants.Type.KEYSYM) {
            return GLFW.glfwGetKey(minecraft.getWindow().getWindow(), key.getValue()) == GLFW.GLFW_PRESS;
        }
        if (key.getType() == InputConstants.Type.MOUSE) {
            return GLFW.glfwGetMouseButton(minecraft.getWindow().getWindow(), key.getValue()) == GLFW.GLFW_PRESS;
        }
        return false;
    }

    private static void notifyDynamicHud(final boolean down) {
        if (ModList.get().isLoaded("auto_fading_survival_hud")) {
            DynamicHudSneakIntegration.setPhysicalSneakDown(down);
        }
    }

    private static void notifyDynamicHudCancel() {
        if (ModList.get().isLoaded("auto_fading_survival_hud")) {
            DynamicHudSneakIntegration.cancelPhysicalSneak();
        }
    }
}
