package com.goodcontent.crossmodfixes.mixin.ae2;

import appeng.api.config.Actionable;
import appeng.blockentity.storage.ChestBlockEntity;
import com.goodcontent.crossmodfixes.compat.ae2.SourcePorts;
import com.goodcontent.crossmodfixes.compat.ae2.SourcePayment;
import java.util.function.DoubleUnaryOperator;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = ChestBlockEntity.class, remap = false)
public abstract class ChestSourceMixin {
    @Unique private SourcePorts.Network gc$network() {
        var grid = ((ChestBlockEntity) (Object) this).getMainNode().getGrid();
        return grid == null ? null : (SourcePorts.Network) grid.getEnergyService();
    }

    // Only the local fallback. The preceding grid-funded draw already paid.
    @WrapOperation(method = "extractAEPower", at = @At(value = "INVOKE",
            target = "Lappeng/blockentity/grid/AENetworkPowerBlockEntity;extractAEPower(DLappeng/api/config/Actionable;)D"),
            require = 1, allow = 1)
    private double gc$local(ChestBlockEntity chest, double amount, Actionable action, Operation<Double> original) {
        var network = gc$network();
        if (network == null) return 0;
        double available = SourcePayment.capLocalDraw(amount, wanted -> original.call(chest, wanted, Actionable.SIMULATE));
        if (available <= 0) return 0;
        return network.gc$draw(available, action, 1, action == Actionable.SIMULATE ? DoubleUnaryOperator.identity()
                : limit -> original.call(chest, limit, action));
    }

    @WrapOperation(method = "isPowered", at = @At(value = "INVOKE",
            target = "Lappeng/blockentity/storage/ChestBlockEntity;getAECurrentPower()D"), require = 1, allow = 1)
    private double gc$localStatus(ChestBlockEntity chest, Operation<Double> original) {
        var network = gc$network();
        return network == null ? 0 : network.gc$draw(2, Actionable.SIMULATE, 1,
                limit -> Math.min(limit, original.call(chest)));
    }
}
