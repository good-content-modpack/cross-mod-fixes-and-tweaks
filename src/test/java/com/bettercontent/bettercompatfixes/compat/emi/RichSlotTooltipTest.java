package com.bettercontent.bettercompatfixes.compat.emi;

import com.mojang.datafixers.util.Either;
import dev.emi.emi.jemi.impl.JemiRecipeSlot;
import dev.emi.emi.jemi.impl.JemiTooltipBuilder;
import java.util.List;
import java.util.Optional;
import mezz.jei.api.forge.ForgeTypes;
import mezz.jei.api.ingredients.IIngredientType;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.common.gui.JeiTooltip;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import org.junit.jupiter.api.Test;
import slimeknights.tconstruct.plugin.jei.util.FluidTooltipCallback;

import static org.junit.jupiter.api.Assertions.*;

class RichSlotTooltipTest {
    @Test void tinkersFluidHoverCanInspectLinesBeforeCheckingTheDisplayedFluid() {
        var slot = new JemiRecipeSlot(RecipeIngredientRole.OUTPUT, null) {
            int queries;
            @Override public <T> Optional<T> getDisplayedIngredient(IIngredientType<T> type) {
                assertSame(ForgeTypes.FLUID_STACK, type);
                queries++;
                return Optional.empty();
            }
        };
        var emi = new JemiTooltipBuilder();
        var callback = FluidTooltipCallback.UNITS;
        assertThrows(AbstractMethodError.class, () -> callback.onRichTooltip(slot, emi));
        RichSlotTooltip.adapt(callback).onRichTooltip(slot, emi);
        assertEquals(1, slot.queries);
        assertTrue(emi.tooltip.isEmpty());
    }

    @Test void meltingFuelInsertionsReachEmiInOrderWithoutAccumulatingBetweenHovers() {
        var temperature = Component.literal("Temperature");
        var multiplier = Component.literal("Multiplier");
        var callback = RichSlotTooltip.adapt((slot, builder) -> {
            var lines = builder.getLines();
            assertTrue(lines.isEmpty());
            lines.addAll(0, List.of(Either.left(temperature), Either.left(multiplier)));
        });
        for (int hover = 0; hover < 2; hover++) {
            var emi = new JemiTooltipBuilder();
            callback.onRichTooltip(null, emi);
            assertEquals(List.of(temperature, multiplier), emi.toLegacyToComponents());
            assertEquals(2, emi.tooltip.size());
        }
    }

    @Test void starcatcherStyleClearAndReplaceOnlyForwardsTheTreasureLines() {
        var treasure = List.<Component>of(Component.literal("Treasure"), Component.literal("Chance"));
        var emi = new JemiTooltipBuilder();
        RichSlotTooltip.adapt((slot, builder) -> {
            builder.add(Component.literal("Discarded"));
            builder.clear();
            builder.addAll(treasure);
        }).onRichTooltip(null, emi);
        assertEquals(treasure, emi.toLegacyToComponents());
    }

    @Test void preservesRichComponentsAndForwardsOnlyTheFinalLines() {
        var icon = new TooltipComponent() {};
        var text = Component.literal("units");
        var output = new JeiTooltip();
        RichSlotTooltip.adapt((slot, builder) -> {
            builder.add(Component.literal("amount"));
            builder.add(icon);
            builder.getLines().remove(0);
            builder.add(text);
        }).onRichTooltip(null, output);
        assertEquals(List.of(Either.right(icon), Either.left(text)), output.getLines());
        assertNull(RichSlotTooltip.adapt(null));
    }
}
