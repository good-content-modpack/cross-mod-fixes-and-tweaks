package com.goodcontent.crossmodfixes.mixin.ae2;

import appeng.api.config.Actionable;
import appeng.api.config.PowerMultiplier;
import appeng.api.networking.IGridNode;
import appeng.me.service.EnergyService;
import com.goodcontent.crossmodfixes.compat.ae2.SourcePorts;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.nbt.CompoundTag;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;
import java.util.function.DoubleUnaryOperator;

@Mixin(value = EnergyService.class, remap = false)
public abstract class SourceEnergyMixin implements SourcePorts.Network {
    @Unique private final SourcePorts gc$index = new SourcePorts();
    @Shadow private List<EnergyService> getConnectedServices() { throw new AssertionError(); }
    @Shadow public abstract double getIdlePowerUsage();
    @Unique private boolean gc$billingIdle;

    public SourcePorts gc$ports() { return gc$index; }

    @Inject(method = "addNode", at = @At("RETURN"), require = 1)
    private void gc$add(IGridNode node, CompoundTag data, CallbackInfo ci) { gc$index.add(node); }

    @Inject(method = "removeNode", at = @At("HEAD"), require = 1)
    private void gc$remove(IGridNode node, CallbackInfo ci) { gc$index.remove(node); }

    @SuppressWarnings("unchecked")
    public double gc$draw(double amount, Actionable action, double multiplier, DoubleUnaryOperator extract) {
        // All overlay members are transformed EnergyService instances, including this one.
        double idle = gc$billingIdle ? 0 : PowerMultiplier.CONFIG.multiply(Math.max(0, getIdlePowerUsage()));
        return SourcePorts.draw((List<SourcePorts.Network>) (List<?>) getConnectedServices(), amount, action, multiplier, idle, extract);
    }

    @WrapMethod(method = "extractAEPower", require = 1, allow = 1)
    private double gc$meter(double amount, Actionable action, PowerMultiplier multiplier, Operation<Double> original) {
        double factor = multiplier.multiply(1);
        if (!(amount > 0 && factor > 0)) return 0;
        if (!gc$billingIdle) {
            // Don't remove/refund jar contents for an empty provider. Keep one idle draw in reserve.
            double idle = PowerMultiplier.CONFIG.multiply(Math.max(0, getIdlePowerUsage())) / factor;
            double available = original.call(amount + idle, Actionable.SIMULATE, multiplier);
            if (available < amount + idle) amount = Math.max(0, available - idle);
            if (action == Actionable.SIMULATE) return gc$draw(amount, action, factor, DoubleUnaryOperator.identity());
        }
        return gc$draw(amount, action, factor, limit -> original.call(limit, action, multiplier));
    }

    // Idle is all-or-nothing. Leave zero-idle probes, debounce and status events to AE2.
    @WrapOperation(method = "onServerEndTick", at = @At(value = "INVOKE", ordinal = 0,
            target = "Lappeng/me/service/EnergyService;extractAEPower(DLappeng/api/config/Actionable;Lappeng/api/config/PowerMultiplier;)D"),
            require = 1, allow = 1)
    private double gc$idle(EnergyService grid, double amount, Actionable action, PowerMultiplier multiplier,
                           Operation<Double> original) {
        gc$billingIdle = true;
        try {
            if (grid.extractAEPower(amount, Actionable.SIMULATE, multiplier) < amount) return 0;
            return original.call(grid, amount, action, multiplier);
        } finally {
            gc$billingIdle = false;
        }
    }
}
