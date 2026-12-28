package com.goodcontent.crossmodfixes.mixin.ae2;

import appeng.api.config.Actionable;
import appeng.api.config.PowerMultiplier;
import appeng.api.networking.IGridNode;
import appeng.hooks.ticking.TickHandler;
import appeng.me.service.EnergyService;
import com.goodcontent.crossmodfixes.compat.ae2.LinkedIdleReserve;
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
    @Shadow private double drainPerTick;
    @Unique private boolean gc$billingIdle;
    @Unique private long gc$idleBilledAt = Long.MIN_VALUE;

    public SourcePorts gc$ports() { return gc$index; }

    @Inject(method = "addNode", at = @At("RETURN"), require = 1)
    private void gc$add(IGridNode node, CompoundTag data, CallbackInfo ci) { gc$index.add(node); }

    @Inject(method = "removeNode", at = @At("HEAD"), require = 1)
    private void gc$remove(IGridNode node, CallbackInfo ci) { gc$index.remove(node); }

    public double gc$pendingIdleAE(long tick) {
        return LinkedIdleReserve.pending(tick, gc$idleBilledAt, drainPerTick, PowerMultiplier.CONFIG.multiply(getIdlePowerUsage()));
    }

    @Unique @SuppressWarnings("unchecked")
    private List<SourcePorts.Network> gc$overlayServices() {
        // All overlay members are transformed EnergyService instances, including this one.
        return (List<SourcePorts.Network>) (List<?>) getConnectedServices();
    }

    @Unique private double gc$idleReserve(List<SourcePorts.Network> overlay) {
        if (gc$billingIdle) return 0; // Idle callers pay in native tick order; only work must reserve the floor.
        long tick = TickHandler.instance().getCurrentTick();
        return LinkedIdleReserve.sum(overlay, service -> service.gc$pendingIdleAE(tick));
    }

    public double gc$draw(double amount, Actionable action, double multiplier, DoubleUnaryOperator extract) {
        var overlay = gc$overlayServices();
        return SourcePorts.draw(overlay, amount, action, multiplier, gc$idleReserve(overlay), extract);
    }

    @WrapMethod(method = "extractAEPower", require = 1, allow = 1)
    private double gc$meter(double amount, Actionable action, PowerMultiplier multiplier, Operation<Double> original) {
        double factor = multiplier.multiply(1);
        if (!(amount > 0 && factor > 0)) return 0;
        var overlay = gc$overlayServices();
        double idleAE = gc$idleReserve(overlay);
        if (!gc$billingIdle) {
            // Use the same aggregate reserve for the native AE preflight and the independent Source budget.
            double idle = idleAE / factor;
            double available = original.call(amount + idle, Actionable.SIMULATE, multiplier);
            amount = LinkedIdleReserve.workAfterReserve(amount, available, idle);
            if (action == Actionable.SIMULATE) {
                return SourcePorts.draw(overlay, amount, action, factor, idleAE, DoubleUnaryOperator.identity());
            }
        }
        return SourcePorts.draw(overlay, amount, action, factor, idleAE, limit -> original.call(limit, action, multiplier));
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
            // AE2 has no second idle attempt this tick, including when funds were insufficient.
            gc$idleBilledAt = TickHandler.instance().getCurrentTick();
            gc$billingIdle = false;
        }
    }
}
