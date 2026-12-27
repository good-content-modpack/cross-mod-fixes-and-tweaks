package com.goodcontent.crossmodfixes.compat.prettypipes;

import me.desht.pneumaticcraft.api.pressure.PressureTier;
import me.desht.pneumaticcraft.common.capabilities.MachineAirHandler;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;

/** Same tier-one handler as the pinned provider's factory, with owner notification on mutation. */
public final class PressurizerAirHandler extends MachineAirHandler {
    private final Runnable changed;

    public PressurizerAirHandler(Runnable changed) {
        super(PressureTier.TIER_ONE, PressurizerAirPolicy.VOLUME);
        this.changed = changed;
    }

    @Override public void addAir(int amount) {
        int before = getAir();
        super.addAir(amount);
        if (getAir() != before) changed.run();
    }

    @Override public void setSideLeaking(Direction direction) {
        Direction before = getSideLeaking();
        super.setSideLeaking(direction);
        if (getSideLeaking() != before) changed.run();
    }

    @Override public void deserializeNBT(CompoundTag tag) {
        var before = serializeNBT();
        loadPersisted(tag);
        if (!before.equals(serializeNBT())) changed.run();
    }

    public void loadPersisted(CompoundTag tag) {
        super.deserializeNBT(tag);
    }
}
