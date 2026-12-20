package com.bettercontent.bettercompatfixes.client;

import com.bettercontent.bettercompatfixes.compat.TconCombatFirstPolicy;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.HitResult;
import net.minecraftforge.entity.PartEntity;
import yesman.epicfight.api.client.camera.EpicFightCameraAPI;
import yesman.epicfight.client.ClientEngine;
import yesman.epicfight.client.events.engine.RenderEngine;
import static com.bettercontent.bettercompatfixes.client.CombatMiningPolicy.*;

/** Client-only adapter. Always recompute: no stale state across swaps, targets or reloads. */
public final class CombatMiningRouting {
    private CombatMiningRouting() {}

    public static Route current() {
        var minecraft = Minecraft.getInstance();
        var player = minecraft.player;
        var patch = ClientEngine.getInstance().getPlayerPatch();
        if (player == null || minecraft.level == null || patch == null || !patch.isEpicFightMode()
                || !TconCombatFirstPolicy.deniesBlockAttack(player)) return Route.NATIVE;

        var camera = EpicFightCameraAPI.getInstance();
        HitResult selected = minecraft.hitResult;
        var cameraHit = camera.getCrosshairHitResult();
        double reach = player.getBlockReach();
        // Exact EF 20.14.17 selection: strict near-camera test, otherwise vanilla fallback.
        if (camera.isTPSMode() && cameraHit != null
                && cameraHit.getLocation().distanceToSqr(player.getEyePosition()) < reach * reach)
            selected = cameraHit;
        var entityHit = selected == null ? null : RenderEngine.asEntityHitResult(selected);
        var blockHit = selected == null ? null : RenderEngine.asBlockHitResult(selected);
        Target target = entityHit != null
                ? (entityHit.getEntity() instanceof LivingEntity || entityHit.getEntity() instanceof PartEntity<?>
                    ? Target.LIVING : Target.NONLIVING)
                : blockHit != null ? Target.BLOCK : Target.NONE;
        return decide(true, true, ItemKind.COMBAT_FIRST, target);
    }
}
