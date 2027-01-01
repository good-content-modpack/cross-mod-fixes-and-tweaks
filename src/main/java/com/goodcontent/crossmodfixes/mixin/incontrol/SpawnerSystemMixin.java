package com.goodcontent.crossmodfixes.mixin.incontrol;

import com.goodcontent.crossmodfixes.compat.InControlSpawnChunks;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "mcjty.incontrol.spawner.SpawnerSystem", remap = false)
public abstract class SpawnerSystemMixin {
    // Reject only this candidate. In Control retains its attempt budget and all native checks.
    @WrapOperation(method = "executeRule(Lmcjty/incontrol/spawner/SpawnerRule;Lnet/minecraft/server/level/ServerLevel;"
            + "Lmcjty/incontrol/mob/DefaultMob;Lnet/minecraft/world/entity/MobCategory;F)V",
            remap = false, require = 1, allow = 1, at = {
                @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerLevel;noCollision(Lnet/minecraft/world/phys/AABB;)Z", remap = false),
                @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerLevel;m_45772_(Lnet/minecraft/world/phys/AABB;)Z", remap = false)
            })
    private static boolean cross_mod_fixes$checkResidentSpawn(ServerLevel level, AABB box, Operation<Boolean> original) {
        return InControlSpawnChunks.ready(box, (x, z) -> level.getChunkSource().getChunkNow(x, z) != null)
                && original.call(level, box);
    }
}
