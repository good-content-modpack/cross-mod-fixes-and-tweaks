package com.goodcontent.crossmodfixes.mixin.minecraft;

import com.goodcontent.crossmodfixes.compat.ConfirmedCutWear;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerPlayerGameMode;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/** Forge 47.x calls ItemStack.mineBlock before it knows whether removeBlock succeeded. */
@Mixin(ServerPlayerGameMode.class)
abstract class ConfirmedCutWearMixin {
    @Shadow @Final protected ServerPlayer player;

    @WrapMethod(method = {"destroyBlock", "m_9280_"}, remap = false, require = 1, allow = 1)
    private boolean cross_mod_fixes$wearAttempt(BlockPos pos, Operation<Boolean> original) {
        return ConfirmedCutWear.breakBlock(player, pos, () -> original.call(pos));
    }

    @WrapOperation(method = {"destroyBlock", "m_9280_"}, remap = false, require = 1, allow = 1,
            at = {
                    @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;mineBlock(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/entity/player/Player;)V"),
                    @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;m_41686_(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/entity/player/Player;)V")
            })
    private void cross_mod_fixes$wearInvocation(ItemStack stack, Level level, BlockState state, BlockPos pos,
                                                Player player, Operation<Void> original) {
        ConfirmedCutWear.mine(stack, () -> original.call(stack, level, state, pos, player));
    }

    @WrapOperation(method = {"destroyBlock", "m_9280_"}, remap = false, require = 1, allow = 1,
            at = @At(value = "INVOKE", ordinal = 1,
                    target = "Lnet/minecraft/server/level/ServerPlayerGameMode;removeBlock(Lnet/minecraft/core/BlockPos;Z)Z"))
    private boolean cross_mod_fixes$confirmedRemoval(ServerPlayerGameMode owner, BlockPos pos, boolean canHarvest,
                                                      Operation<Boolean> original) {
        boolean removed = original.call(owner, pos, canHarvest);
        ConfirmedCutWear.removed(pos, removed);
        return removed;
    }
}
