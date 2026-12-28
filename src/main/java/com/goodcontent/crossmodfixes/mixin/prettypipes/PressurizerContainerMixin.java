package com.goodcontent.crossmodfixes.mixin.prettypipes;

import com.goodcontent.crossmodfixes.compat.prettypipes.PneumaticPressurizer;
import com.goodcontent.crossmodfixes.compat.prettypipes.PressurizerAirPolicy;
import com.goodcontent.crossmodfixes.compat.prettypipes.PressurizerAirSnapshot;
import com.goodcontent.crossmodfixes.compat.prettypipes.PressurizerMenuAir;
import de.ellpeck.prettypipes.pressurizer.PressurizerBlockEntity;
import de.ellpeck.prettypipes.pressurizer.PressurizerContainer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import com.goodcontent.crossmodfixes.compat.prettypipes.PressurizerAirDataSlot;
import net.minecraft.world.inventory.MenuType;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = PressurizerContainer.class, remap = false)
public abstract class PressurizerContainerMixin extends AbstractContainerMenu implements PressurizerMenuAir {
    @Shadow @Final public PressurizerBlockEntity tile;
    @Unique private final PressurizerAirSnapshot bc$airSnapshot = new PressurizerAirSnapshot();

    protected PressurizerContainerMixin(MenuType<?> type, int id) { super(type, id); }

    @Inject(method = "<init>", at = @At("RETURN"), require = 1)
    private void bc$syncAir(MenuType<?> type, int id, Player player, BlockPos pos, CallbackInfo ci) {
        addDataSlot(new PressurizerAirDataSlot(() -> bc$onServer()
                ? bc$airSnapshot.sampleLow(bc$getMenuAir()) : PressurizerAirPolicy.low(bc$getMenuAir()), bc$airSnapshot::receiveLow));
        addDataSlot(new PressurizerAirDataSlot(() -> bc$onServer()
                ? bc$airSnapshot.sampledHigh() : PressurizerAirPolicy.high(bc$getMenuAir()), bc$airSnapshot::receiveHigh));
        addDataSlot(new PressurizerAirDataSlot(() -> bc$onServer()
                ? bc$airSnapshot.revision() : bc$airSnapshot.receivedRevision(), bc$airSnapshot::commit));
    }

    @Unique private boolean bc$onServer() {
        return tile.getLevel() != null && !tile.getLevel().isClientSide;
    }

    @Override public int bc$getMenuAir() {
        return bc$onServer() ? ((PneumaticPressurizer) tile).bc$getAirHandler().getAir() : bc$airSnapshot.received();
    }
}
