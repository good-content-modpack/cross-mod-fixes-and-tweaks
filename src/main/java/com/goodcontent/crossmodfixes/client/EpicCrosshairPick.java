package com.goodcontent.crossmodfixes.client;

import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import yesman.epicfight.api.client.camera.EpicFightCameraAPI;
import yesman.epicfight.client.events.engine.RenderEngine;

/** Shared by the optional Epic Fight input and HUD adapters. */
final class EpicCrosshairPick {
    private EpicCrosshairPick() {}

    static HitResult current(Minecraft minecraft) {
        var camera = EpicFightCameraAPI.getInstance();
        var player = minecraft.player;
        boolean tps = camera.isTPSMode() && player != null;
        var cameraHit = tps ? camera.getCrosshairHitResult() : null;
        double reach = player == null ? 0 : player.getBlockReach();
        return select(minecraft.hitResult, cameraHit, tps,
                cameraHit == null ? Double.POSITIVE_INFINITY : cameraHit.getLocation().distanceToSqr(player.getEyePosition()),
                reach * reach);
    }

    static <T> T select(T vanilla, T camera, boolean tps, double distanceSquared, double limitSquared) {
        return tps && camera != null && distanceSquared < limitSquared ? camera : vanilla;
    }

    static EntityHitResult entity(HitResult pick) {
        return pick == null ? null : RenderEngine.asEntityHitResult(pick);
    }
}
