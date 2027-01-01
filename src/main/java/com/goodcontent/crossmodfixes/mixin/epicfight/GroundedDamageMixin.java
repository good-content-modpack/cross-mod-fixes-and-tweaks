package com.goodcontent.crossmodfixes.mixin.epicfight;

import com.goodcontent.crossmodfixes.compat.epicfight.GroundedBalance;
import com.goodcontent.crossmodfixes.compat.epicfight.StyleCombat;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.registries.ForgeRegistries;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import slimeknights.tconstruct.library.tools.item.IModifiable;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;
import slimeknights.tconstruct.library.tools.stat.ToolStats;
import yesman.epicfight.api.animation.types.AttackAnimation;
import yesman.epicfight.api.utils.math.ValueModifier;
import yesman.epicfight.world.capabilities.entitypatch.LivingEntityPatch;
import yesman.epicfight.world.capabilities.entitypatch.player.ServerPlayerPatch;
import yesman.epicfight.world.damagesource.EpicFightDamageSource;

/** Add only the tool's correction to a fresh, grounded main-hand EF source. No
 * mutation of item stats, projectile launch, Bonk, sprint charge or secondary hits. */
@Mixin(value = AttackAnimation.class, remap = false)
abstract class GroundedDamageMixin {
    @Inject(method = "getEpicFightDamageSource(Lyesman/epicfight/world/capabilities/entitypatch/LivingEntityPatch;Lnet/minecraft/world/entity/Entity;Lyesman/epicfight/api/animation/types/AttackAnimation$Phase;)Lyesman/epicfight/world/damagesource/EpicFightDamageSource;",
            at = @At("RETURN"), require = 1, allow = 1)
    private void gc$grounded(LivingEntityPatch<?> living, Entity victim, AttackAnimation.Phase phase,
                             CallbackInfoReturnable<EpicFightDamageSource> result) {
        if (!(living instanceof ServerPlayerPatch patch) || phase == null || phase.hand != InteractionHand.MAIN_HAND) return;
        var player = patch.getOriginal();
        var stack = player.getMainHandItem();
        if (!player.onGround() || player.isPassenger() || player.isSprinting() || !(stack.getItem() instanceof IModifiable)) return;
        float delta = GroundedBalance.delta(ForgeRegistries.ITEMS.getKey(stack.getItem()));
        if (delta == 0) return;
        var combo = StyleCombat.combo(patch.getHoldingItemCapability(InteractionHand.MAIN_HAND), patch);
        if (combo == null) return;
        for (int i = 0; i < combo.size() - 2; i++) {
            if (combo.get(i).get() != (Object) this) continue;
            float damage = ToolStack.from(stack).getStats().get(ToolStats.ATTACK_DAMAGE);
            result.getReturnValue().attachDamageModifier(ValueModifier.adder(damage * delta));
            return;
        }
    }
}
