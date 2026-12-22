package com.bettercontent.bettercompatfixes.compat.emi;

import mezz.jei.api.gui.builder.ITooltipBuilder;
import mezz.jei.api.gui.ingredient.IRecipeSlotRichTooltipCallback;
import mezz.jei.common.gui.JeiTooltip;

/** EMI draws the base ingredient separately and gives the callback an empty builder for additions. */
public final class RichSlotTooltip {
    private RichSlotTooltip() {}

    public static IRecipeSlotRichTooltipCallback adapt(IRecipeSlotRichTooltipCallback callback) {
        if (callback == null) return null; // Keep EMI's legacy callback branch reachable.
        return (slot, output) -> {
            // TCon inspects and edits getLines() directly. EMI's JemiTooltipBuilder lacks that method.
            var additions = new JeiTooltip();
            callback.onRichTooltip(slot, additions);
            forward(additions, output);
        };
    }

    static void forward(JeiTooltip tooltip, ITooltipBuilder output) {
        for (var line : tooltip.getLines()) {
            line.ifLeft(output::add).ifRight(output::add);
        }
    }
}
