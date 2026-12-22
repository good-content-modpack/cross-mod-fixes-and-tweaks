package com.bettercontent.bettercompatfixes.client.starcatcher;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.IdentityHashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector3f;

public final class RodTips {
    private static final Frames<Player, ItemStack> TIPS = new Frames<>();
    private static PoseStack worldStack;
    private static boolean awaitingHand;

    @SubscribeEvent
    public static void renderTick(TickEvent.RenderTickEvent event) {
        awaitingHand = false;
    }

    private RodTips() {}

    @SubscribeEvent
    public static void stage(RenderLevelStageEvent event) {
        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_SKY) {
            awaitingHand = false;
            worldStack = event.getPoseStack();
            TIPS.begin(worldStack.last().pose(), event.getCamera().getPosition());
        } else if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_ENTITIES) {
            worldStack = null;
            // Oculus draws solid hands before translucents; vanilla draws after the level.
            // Arm once for both paths, after world entities (including shadow poses).
            awaitingHand = true;
        }
    }

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        worldStack = null;
        awaitingHand = false;
        TIPS.clear();
    }

    private static boolean firstPerson(Player player) {
        Minecraft mc = Minecraft.getInstance();
        return mc.options.getCameraType().isFirstPerson() && (player == mc.player || player == mc.getCameraEntity());
    }

    public static void capture(Player player, ItemStack rod, InteractionHand hand, PoseStack pose) {
        boolean first = firstPerson(player);
        if (first ? !awaitingHand || player != Minecraft.getInstance().player : pose != worldStack) return;
        // Match RenderItemBase's display context and ItemInHandRenderer's model seed.
        boolean left = hand == InteractionHand.OFF_HAND;
        var context = left ? ItemDisplayContext.THIRD_PERSON_LEFT_HAND : ItemDisplayContext.THIRD_PERSON_RIGHT_HAND;
        var model = Minecraft.getInstance().getItemRenderer().getModel(rod, player.level(), player, player.getId() + context.ordinal());
        pose.pushPose();
        try {
            model.applyTransform(context, pose, left);
            if (first) {
                awaitingHand = false;
                TIPS.captureHand(player, rod, pose.last().pose(), RenderSystem.getProjectionMatrix());
            } else {
                TIPS.capture(player, rod, pose.last().pose());
            }
        } finally {
            pose.popPose();
        }
    }

    public static Vec3 lookup(Player player, ItemStack rod) {
        if (worldStack == null) return null;
        return firstPerson(player) ? TIPS.lookupHand(player, rod, RenderSystem.getProjectionMatrix())
                : TIPS.lookup(player, rod);
    }

    // The bobber may render before its owner. Keep at most one previous frame, keyed by identity.
    static final class Frames<P, R> {
        private record Tip<R>(R rod, Vec3 position) {}
        private Map<P, Tip<R>> current = new IdentityHashMap<>();
        private Map<P, Tip<R>> previous = new IdentityHashMap<>();
        private final Matrix4f inverseView = new Matrix4f();
        private Vec3 camera;
        private record Hand<P, R>(P player, R rod, Vector3f screen) {}
        private Hand<P, R> pendingHand, lastHand;

        void begin(Matrix4fc view, Vec3 camera) {
            lastHand = pendingHand;
            pendingHand = null;
            var spare = previous;
            previous = current;
            current = spare;
            current.clear();
            inverseView.set(view).invert();
            this.camera = camera;
        }

        private static Vector3f modelTip(Matrix4fc modelView) {
            // Center of texel (14, 0) on the centered 16x16 Starcatcher cast model.
            return modelView.transformPosition(new Vector3f(6.5f / 16, 7.5f / 16, 0));
        }

        // Hands draw after entities with a separate FOV. Keep screen coordinates for one
        // frame, not an old world position that would trail camera movement.
        void captureHand(P player, R rod, Matrix4fc modelView, Matrix4fc projection) {
            var tip = modelTip(modelView);
            pendingHand = null;
            if (tip.z >= 0) return;
            float viewZ = tip.z;
            projection.transformProject(tip);
            // Oculus compresses hand clip depth. Keep the actual view-space depth instead.
            if (!tip.isFinite() || Math.abs(tip.z) > 1) return;
            tip.z = viewZ;
            pendingHand = new Hand<>(player, rod, tip);
        }

        Vec3 lookupHand(P player, R rod, Matrix4fc projection) {
            if (lastHand == null || lastHand.player != player || lastHand.rod != rod) return null;
            var screen = lastHand.screen;
            var tip = projection.transformProject(new Vector3f(0, 0, screen.z));
            new Matrix4f(projection).invert().transformProject(tip.set(screen.x, screen.y, tip.z));
            inverseView.transformPosition(tip);
            return tip.isFinite() ? camera.add(tip.x, tip.y, tip.z) : null;
        }

        void capture(P player, R rod, Matrix4fc modelView) {
            var tip = modelTip(modelView);
            inverseView.transformPosition(tip);
            current.put(player, new Tip<>(rod, camera.add(tip.x, tip.y, tip.z)));
        }

        Vec3 lookup(P player, R rod) {
            var tip = current.get(player);
            if (tip == null) tip = previous.get(player);
            return tip != null && tip.rod == rod ? tip.position : null;
        }

        void clear() {
            current.clear();
            lastHand = pendingHand = null;
            previous.clear();
        }
    }
}
