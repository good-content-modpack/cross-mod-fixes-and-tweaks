package com.goodcontent.crossmodfixes.mixin.dynamictrees;

import com.goodcontent.crossmodfixes.compat.DynamicTreesFellingWear;
import com.goodcontent.crossmodfixes.compat.FallenTrunk;
import com.ferreusveritas.dynamictrees.entity.FallingTreeEntity;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.goodcontent.crossmodfixes.config.BcFixesConfig;
import com.ferreusveritas.dynamictrees.block.branch.BranchBlock;
import com.ferreusveritas.dynamictrees.systems.nodemapper.NetVolumeNode;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.util.FakePlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = BranchBlock.class, remap = false)
abstract class FellingBranchMixin {
    // Unsupported trees also use HARVEST, but don't come through this player cut.
    @ModifyExpressionValue(method = "futureBreak", at = @At(value = "INVOKE",
            target = "Lcom/ferreusveritas/dynamictrees/entity/FallingTreeEntity;dropTree(Lnet/minecraft/world/level/Level;Lcom/ferreusveritas/dynamictrees/util/BranchDestructionData;Ljava/util/List;Lcom/ferreusveritas/dynamictrees/entity/FallingTreeEntity$DestroyType;)Lcom/ferreusveritas/dynamictrees/entity/FallingTreeEntity;"),
            require = 1, allow = 1)
    private FallingTreeEntity crossmod$markPlayerCut(FallingTreeEntity tree, @Local(argsOnly = true) LivingEntity cutter) {
        if (tree != null && cutter instanceof ServerPlayer player && !(player instanceof FakePlayer)
                && !player.isCreative() && !player.isSpectator()) {
            tree.getPersistentData().putUUID(FallenTrunk.CUTTER, player.getUUID());
        }
        return tree;
    }

    // Wrap only the felling call site. Stripping shares damageAxe but never enters this scope.
    @WrapOperation(method = "futureBreak", at = @At(value = "INVOKE",
            target = "Lcom/ferreusveritas/dynamictrees/block/branch/BranchBlock;damageAxe(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/ItemStack;ILcom/ferreusveritas/dynamictrees/systems/nodemapper/NetVolumeNode$Volume;Z)V"),
            require = 1, expect = 1, allow = 1)
    private void betterContent$scopeDeferredFelling(BranchBlock branch, LivingEntity entity,
            ItemStack stack, int radius, NetVolumeNode.Volume volume, boolean forBlockBreak,
            Operation<Void> original) {
        int multiplier = BcFixesConfig.dynamicTreesFellingDurabilityMultiplier();
        if (multiplier == 1 || !forBlockBreak || !(entity instanceof ServerPlayer player)
                || entity instanceof FakePlayer || player.getMainHandItem() != stack) {
            original.call(branch, entity, stack, radius, volume, forBlockBreak);
            return;
        }
        try (var ignored = DynamicTreesFellingWear.enter(player, stack, multiplier)) {
            original.call(branch, entity, stack, radius, volume, forBlockBreak);
        }
    }
}
