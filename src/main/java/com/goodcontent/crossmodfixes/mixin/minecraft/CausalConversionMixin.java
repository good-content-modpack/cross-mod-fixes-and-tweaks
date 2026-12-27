package com.goodcontent.crossmodfixes.mixin.minecraft;

import com.goodcontent.crossmodfixes.api.CausalMobSpawns;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.ArrayList;
import java.util.List;

@Mixin(Mob.class)
public abstract class CausalConversionMixin {
    @WrapMethod(method = {"convertTo", "m_21406_"}, remap = false, require = 1)
    private Mob betterContent$conversionCause(EntityType<? extends Mob> type, boolean equipment,
                                              Operation<Mob> original) {
        try {
            return CausalMobSpawns.as((Mob) (Object) this, () -> original.call(type, equipment));
        } catch (CausalMobSpawns.ConversionRejected rejected) {
            return null;
        }
    }

    @WrapOperation(method = {"convertTo", "m_21406_"}, at = {
            @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;copyAndClear()Lnet/minecraft/world/item/ItemStack;"),
            @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;m_278832_()Lnet/minecraft/world/item/ItemStack;")
    }, remap = false, require = 1, allow = 1)
    private ItemStack betterContent$copyConversionEquipment(ItemStack source, Operation<ItemStack> original,
                                                           @Share("conversionEquipment") LocalRef<List<ItemStack>> equipment) {
        if (((Mob) (Object) this).level().isClientSide()) return original.call(source);
        if (equipment.get() == null) equipment.set(new ArrayList<>());
        equipment.get().add(source);
        return source.copy();
    }

    @WrapOperation(method = {"convertTo", "m_21406_"}, at = {
            @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"),
            @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;m_7967_(Lnet/minecraft/world/entity/Entity;)Z")
    }, remap = false, require = 1, allow = 1)
    private boolean betterContent$commitConversion(Level level, Entity replacement, Operation<Boolean> original,
                                                    @Share("conversionEquipment") LocalRef<List<ItemStack>> equipment) {
        boolean inserted = original.call(level, replacement);
        if (level.isClientSide()) return inserted;
        // Vanilla ignores this boolean and then dismounts and discards the source. Exit
        // before either side effect if Forge, the Director, or the world refused the child.
        if (!inserted) throw new CausalMobSpawns.ConversionRejected();
        if (equipment.get() != null) equipment.get().forEach(stack -> stack.setCount(0));
        return true;
    }
}
