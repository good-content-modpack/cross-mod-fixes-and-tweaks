package com.goodcontent.crossmodfixes.client;

import com.goodcontent.crossmodfixes.compat.DeepVoidFallBoundary;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.world.level.Level;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.opengl.GL11;

@Mod.EventBusSubscriber(modid = "cross_mod_fixes", value = Dist.CLIENT)
public final class VoidBackdropRenderer {
    private VoidBackdropRenderer() {}

    @SubscribeEvent
    public static void afterSky(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_SKY) return;
        var mc = Minecraft.getInstance();
        if (mc.level == null || mc.level.dimension() != Level.OVERWORLD) return;
        double planeY = DeepVoidFallBoundary.threshold(mc.level.getMinBuildHeight()) - 1;
        double drop = event.getCamera().getPosition().y - planeY;
        if (!(drop > 0)) return;

        // This is a sky backdrop, not terrain geometry. Put its angular silhouette
        // wholly inside the far plane, steep enough to stay behind the near plane.
        var sky = skyPlane(mc.gameRenderer.getDepthFar(), drop);
        float r = sky.radius();
        float y = -sky.drop();
        var pose = event.getPoseStack().last().pose();
        var previousShader = RenderSystem.getShader();
        boolean depthWrite = GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK);
        try {
            RenderSystem.depthMask(false);
            RenderSystem.setShader(GameRenderer::getPositionColorShader);
            var buffer = Tesselator.getInstance().getBuilder();
            buffer.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
            buffer.vertex(pose, -r, y, -r).color(0, 0, 0, 255).endVertex();
            buffer.vertex(pose, -r, y,  r).color(0, 0, 0, 255).endVertex();
            buffer.vertex(pose,  r, y,  r).color(0, 0, 0, 255).endVertex();
            buffer.vertex(pose,  r, y, -r).color(0, 0, 0, 255).endVertex();
            BufferUploader.drawWithShader(buffer.end());
        } finally {
            RenderSystem.depthMask(depthWrite);
            RenderSystem.setShader(() -> previousShader);
        }
    }

    record SkyPlane(float radius, float drop) {}
    static SkyPlane skyPlane(float far, double physicalDrop) {
        float radius = far * .4F;
        float depth = Math.max(.1F, (float) Math.min(physicalDrop, radius * .005));
        return new SkyPlane(radius, depth);
    }
}
