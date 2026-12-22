package com.bettercontent.bettercompatfixes.compat.emi;

import dev.emi.emi.api.widget.Bounds;
import dev.emi.emi.api.widget.WidgetHolder;
import dev.emi.emi.jemi.impl.JemiTooltipBuilder;
import java.util.List;
import mezz.jei.api.gui.widgets.IRecipeWidget;
import mezz.jei.common.gui.JeiTooltip;
import mezz.jei.library.gui.recipes.RecipeWidgetRenderer;

/** Draw just the JEI extras after EMI's slots, without drawing a second recipe or replacing slot input. */
public final class RecipeSlotExtras {
    private RecipeSlotExtras() {}

    public static void add(WidgetHolder holder, List<IRecipeWidget> widgets, int width, int height) {
        if (widgets.isEmpty()) return;
        var overlay = holder.addDrawable(0, 0, width, height, (graphics, mouseX, mouseY, delta) -> {
            var pose = graphics.pose();
            RecipeWidgetRenderer.forEachWidget(widgets, mouseX, mouseY, (widget, position, x, y) -> {
                pose.pushPose();
                try {
                    pose.translate(position.x(), position.y(), 0);
                    widget.drawWidget(graphics, x, y);
                } finally {
                    pose.popPose();
                }
            });
        });
        overlay.tooltip((mouseX, mouseY) -> {
            if (!overlay.getBounds().contains(mouseX, mouseY)) return List.of();
            var tooltip = new JeiTooltip();
            RecipeWidgetRenderer.forEachWidget(widgets, mouseX, mouseY, (widget, position, x, y) -> {
                // Match EMI's exclusive right/bottom edges. TCon's amount widget relies on caller hit testing.
                var rect = widget.getScreenRectangle();
                if (rect == null || new Bounds(rect.left(), rect.top(), rect.width(), rect.height()).contains(mouseX, mouseY)) {
                    widget.getTooltip(tooltip, x, y);
                }
            });
            if (tooltip.isEmpty()) return List.of();
            var output = new JemiTooltipBuilder();
            RichSlotTooltip.forward(tooltip, output);
            return output.tooltip;
        });
    }
}
