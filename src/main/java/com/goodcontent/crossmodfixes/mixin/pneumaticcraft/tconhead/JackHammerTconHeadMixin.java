package com.goodcontent.crossmodfixes.mixin.pneumaticcraft.tconhead;

import com.goodcontent.crossmodfixes.compat.pneumaticcraft.StoredJackhammerHead;
import com.goodcontent.crossmodfixes.compat.pneumaticcraft.TconJackhammerHeadPolicy;
import com.goodcontent.crossmodfixes.compat.pneumaticcraft.TconJackhammerHeadWear;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import me.desht.pneumaticcraft.common.item.DrillBitItem;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;

@Mixin(targets = "me.desht.pneumaticcraft.common.item.JackHammerItem", remap = false)
abstract class JackHammerTconHeadMixin {
    @Inject(method = "getDrillBit", at = @At("HEAD"), cancellable = true, remap = false)
    private void betterContent$useTconHeadTier(final ItemStack jackhammer,
                                               final CallbackInfoReturnable<DrillBitItem.DrillBitType> cir) {
        if (!StoredJackhammerHead.present(jackhammer)) return;
        if (!StoredJackhammerHead.canResolve()) {
            cir.setReturnValue(DrillBitItem.DrillBitType.NONE);
            return;
        }
        final ItemStack head = TconJackhammerHeadPolicy.readInstalledHead(jackhammer);
        cir.setReturnValue(TconJackhammerHeadPolicy.wornOut(head)
                ? DrillBitItem.DrillBitType.NONE
                : TconJackhammerHeadPolicy.drillBitType(head));
    }

    @ModifyReturnValue(method = {"getDestroySpeed(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/level/block/state/BlockState;)F",
            "m_8102_(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/level/block/state/BlockState;)F"},
            at = @At("RETURN"), remap = false, require = 1)
    private float betterContent$scaleByMaterialSpeed(final float original, final ItemStack jackhammer) {
        if (!StoredJackhammerHead.canResolve()) return original;
        final ItemStack head = TconJackhammerHeadPolicy.readInstalledHead(jackhammer);
        if (head.isEmpty() || TconJackhammerHeadPolicy.wornOut(head)) return original;
        return original * TconJackhammerHeadPolicy.miningSpeedScale(TconJackhammerHeadPolicy.miningSpeed(head));
    }

    @WrapOperation(method = "lambda$onBlockStartBreak$1", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/block/state/BlockState;onDestroyedByPlayer(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/entity/player/Player;ZLnet/minecraft/world/level/material/FluidState;)Z"),
            require = 1, allow = 1, remap = false)
    private boolean betterContent$preventOverrun(BlockState state, Level level, BlockPos pos, Player player,
                                                  boolean willHarvest, FluidState fluid, Operation<Boolean> original,
                                                  @Local(argsOnly = true) ItemStack jackhammer) {
        if (StoredJackhammerHead.present(jackhammer) && (!StoredJackhammerHead.canResolve()
                || TconJackhammerHeadPolicy.wornOut(TconJackhammerHeadPolicy.readInstalledHead(jackhammer)))) return false;
        return original.call(state, level, pos, player, willHarvest, fluid);
    }

    // The pinned native loop awards ITEM_USED only after positive removal, drops, and XP.
    @Inject(method = "lambda$onBlockStartBreak$1", at = {
            @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Player;awardStat(Lnet/minecraft/stats/Stat;)V", shift = At.Shift.AFTER),
            @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Player;m_36246_(Lnet/minecraft/stats/Stat;)V", shift = At.Shift.AFTER)
    }, require = 1, allow = 1, remap = false)
    private void betterContent$chargeWearAfterHarvest(CallbackInfo ci, @Local(argsOnly = true) ItemStack jackhammer) {
        if (StoredJackhammerHead.canResolve()) TconJackhammerHeadWear.afterSuccessfulHarvest(jackhammer);
    }

    @ModifyConstant(
            method = "lambda$onBlockStartBreak$1",
            constant = @org.spongepowered.asm.mixin.injection.Constant(floatValue = 50.0f),
            require = 1,
            remap = false)
    private float betterContent$scalePerBlockAirCost(final float baseReservation, final ItemStack jackhammer) {
        if (!StoredJackhammerHead.canResolve()) return baseReservation;
        final ItemStack head = TconJackhammerHeadPolicy.readInstalledHead(jackhammer);
        if (head.isEmpty() || TconJackhammerHeadPolicy.wornOut(head)) return baseReservation;
        return TconJackhammerHeadPolicy.scaledAirReservation((int) baseReservation, TconJackhammerHeadPolicy.miningSpeed(head));
    }
}
