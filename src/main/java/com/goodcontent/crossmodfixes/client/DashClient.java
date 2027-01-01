package com.goodcontent.crossmodfixes.client;

import com.alrex.parcool.api.action.ParCoolActionEvent;
import com.alrex.parcool.api.stamina.AbstractLocalStamina;
import com.alrex.parcool.common.Parkourability;
import com.alrex.parcool.common.action.impl.Dodge;
import com.goodcontent.crossmodfixes.compat.epicfight.DodgePolicy;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.MovementInputUpdateEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import org.lwjgl.glfw.GLFW;

/** Use ParCool's local movement path, never its Dodge action, pose or damage protection. */
public final class DashClient {
    private static final Dash DASH = new Dash();
    private static final boolean EPIC_FIGHT = ModList.get().isLoaded("epicfight");
    private static LocalPlayer owner;
    private static Dash.Step scheduled;
    private static Vec3 start;

    private DashClient() {}

    @SubscribeEvent
    public static void blockRoll(ParCoolActionEvent.TryToStart event) {
        // Existing worlds can still have Dodge enabled in their own serverconfig.
        if (event.getAction() instanceof Dodge) event.setCanceled(true);
    }

    private static boolean controlling(Minecraft mc) {
        return mc.player != null && mc.getCameraEntity() == mc.player && mc.screen == null
                && mc.isWindowActive() && !mc.isPaused();
    }

    @SubscribeEvent
    public static void clientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.START) return;
        var mc = Minecraft.getInstance();
        if (owner != mc.player || !controlling(mc)) {
            DASH.reset();
            scheduled = null;
            start = null;
            owner = mc.player;
        }
    }

    @SubscribeEvent
    public static void key(InputEvent.Key event) {
        if (event.getAction() != GLFW.GLFW_PRESS) return; // never count held-key repeats
        var mc = Minecraft.getInstance();
        if (!controlling(mc) || owner != mc.player) return;
        var keys = mc.options;
        int key = event.getKey(), scan = event.getScanCode();
        if (keys.keyLeft.matches(key, scan) && keys.keyLeft.isDown()) DASH.press(Dash.Direction.LEFT, Util.getMillis());
        else if (keys.keyDown.matches(key, scan) && keys.keyDown.isDown()) DASH.press(Dash.Direction.BACK, Util.getMillis());
        else if (keys.keyRight.matches(key, scan) && keys.keyRight.isDown()) DASH.press(Dash.Direction.RIGHT, Util.getMillis());
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void movement(MovementInputUpdateEvent event) {
        if (DASH.idle() || scheduled != null || !(event.getEntity() instanceof LocalPlayer player) || owner != player) return;
        var parkour = Parkourability.get(player);
        if (!controlling(Minecraft.getInstance()) || !player.isAlive() || !player.onGround()
                || player.isPassenger() || player.isSleeping() || player.isSpectator() || player.noPhysics
                || player.getAbilities().flying || player.isFallFlying() || player.isInWaterOrBubble() || player.isInLava()
                || event.getInput().jumping || parkour == null || !parkour.isActive() || (EPIC_FIGHT && DodgePolicy.locked(player))
                || !(parkour.getStamina() instanceof AbstractLocalStamina stamina)) {
            DASH.reset();
            return;
        }
        var movement = parkour.getBehaviorEnforcer();
        if (movement.getEnforcedPosition() != null || movement.getEnforcedMovePoint() != null
                || movement.getEnforcedDeltaMovement() != null) {
            DASH.reset();
            return;
        }
        var step = DASH.next(player.getYRot(), stamina.value(), stamina.isExhausted());
        if (step == null) return;

        // Replace (don't add to) the next SELF move only. Vanilla still clips the player
        // bounding box against obstacles and sends the resulting position normally.
        scheduled = step;
        movement.setMarkerEnforcingDeltaMovement(() -> scheduled == step && start == null, () -> {
            start = player.position();
            return new Vec3(step.x(), player.getDeltaMovement().y, step.z());
        });
    }

    @SubscribeEvent
    public static void afterTravel(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !event.side.isClient() || event.player != owner || scheduled == null) return;
        var step = scheduled;
        scheduled = null;
        if (start == null) {
            // Another movement owner superseded the marker. Never run an unpaid tail.
            DASH.stop();
            return;
        }
        var from = start;
        start = null;
        // Don't carry the dash velocity through friction into the next ordinary step.
        owner.setDeltaMovement(owner.getDeltaMovement().multiply(0, 1, 0));
        var travel = owner.position().subtract(from);
        boolean moved = travel.horizontalDistanceSqr() > 1.0e-8;
        if (!moved || owner.horizontalCollision || !owner.onGround()) DASH.stop();
        if (!moved) return;
        if (step.first()) {
            var stamina = AbstractLocalStamina.get(owner);
            stamina.consume(Dash.COST);
            if (net.minecraftforge.fml.ModList.get().isLoaded("epicfight"))
                com.goodcontent.crossmodfixes.compat.stamina.SharedStamina.dash();
            stamina.sync();
            owner.playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 0.55f, 1.35f);
        }
        for (int i = 0; i < 3; i++) {
            double fraction = i / 3.0;
            owner.level().addParticle(ParticleTypes.CLOUD, from.x + travel.x * fraction, from.y + 0.08,
                    from.z + travel.z * fraction, -travel.x * 0.07, 0.015, -travel.z * 0.07);
        }
    }
}
