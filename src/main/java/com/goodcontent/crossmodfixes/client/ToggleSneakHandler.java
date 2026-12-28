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
    private static java.lang.ref.WeakReference<net.minecraft.client.player.LocalPlayer> lastPlayer = new java.lang.ref.WeakReference<>(null);
    private static boolean wasCustomOwner;
    private static boolean inputPaused;

    private ToggleSneakHandler() {}

    public interface RawShift {
        void crossModFixes$writeCrouchState(boolean down);
    }

    public static boolean containsCustomLatch(Minecraft minecraft) {
        return minecraft.player != null && minecraft.gameMode != null
                && minecraft.gameMode.getPlayerMode() == GameType.SURVIVAL && minecraft.player.isAlive()
                && supportsPhysicalPolling(minecraft.options.keyShift.getKey()) && BcFixesConfig.toggleSneak();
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
        final var player = minecraft.player;
        final KeyMapping sneak = minecraft.options.keyShift;
        final boolean customOwner = containsCustomLatch(minecraft);
        final boolean acceptsInput = minecraft.screen == null && minecraft.isWindowActive();
        final boolean physicalKeyDown = player != null && minecraft.isWindowActive() && physicalKeyDown(minecraft, sneak.getKey());
        final boolean playerChanged = lastPlayer.get() != player;
        if (playerChanged) lastPlayer = new java.lang.ref.WeakReference<>(player);
        if (playerChanged || customOwner != wasCustomOwner) {
            LATCH.seed(physicalKeyDown);
            inputPaused = !acceptsInput;
            if (wasCustomOwner || customOwner) {
                boolean water = player != null && player.isInWaterOrBubble();
                writeCrouch(sneak, acceptsInput && (water ? physicalKeyDown
                        : holdAfterWater(minecraft.options.toggleCrouch().get(), customOwner, physicalKeyDown)));
                notifyDynamicHudCancel();
            }
            wasCustomOwner = customOwner;
        }
        if (event.phase == TickEvent.Phase.START) {
            if (customOwner && LATCH.latched() && acceptsInput
                    && (minecraft.options.keyJump.isDown() || minecraft.options.keySprint.isDown()
                        || minecraft.player.isSprinting() || minecraft.player.isInWaterOrBubble())) {
                LATCH.clearLatch();
                writeCrouch(minecraft.options.keyShift, false);
            }
            return;
        }
        if (event.phase != TickEvent.Phase.END) return;

        if (!acceptsInput || player == null || !player.isAlive() || minecraft.gameMode == null
                || minecraft.gameMode.getPlayerMode() != GameType.SURVIVAL || !supportsPhysicalPolling(sneak.getKey())) {
            inputPaused = true;
            notifyDynamicHudCancel();
            return;
        }
        notifyDynamicHud(physicalKeyDown);
        if (!customOwner) return;
        if (inputPaused) {
            LATCH.syncKey(physicalKeyDown);
            inputPaused = false;
        }

        // Water uses hold-to-descend. Seed the edge detector, but never latch while underwater.
        if (player.isInWaterOrBubble()) {
            LATCH.seed(physicalKeyDown);
            writeCrouch(sneak, physicalKeyDown);
            return;
        }
        final boolean movementClearsLatch = minecraft.player.isPassenger() || minecraft.options.keyJump.isDown()
                || minecraft.options.keySprint.isDown() || minecraft.player.isSprinting();
        writeCrouch(sneak, LATCH.update(physicalKeyDown, movementClearsLatch));
    }

    public static boolean supportsPhysicalPolling(InputConstants.Key key) {
        return key != InputConstants.UNKNOWN && (key.getType() == InputConstants.Type.KEYSYM
                || key.getType() == InputConstants.Type.MOUSE);
    }

    public static boolean physicalKeyDown(final Minecraft minecraft, final InputConstants.Key key) {
        if (!supportsPhysicalPolling(key)) return false;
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
