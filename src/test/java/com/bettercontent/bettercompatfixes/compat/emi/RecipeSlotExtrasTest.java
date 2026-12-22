package com.bettercontent.bettercompatfixes.compat.emi;

import dev.emi.emi.screen.WidgetGroup;
import java.util.List;
import mezz.jei.api.gui.builder.ITooltipBuilder;
import mezz.jei.api.gui.widgets.IRecipeWidget;
import mezz.jei.common.gui.elements.DrawableBlank;
import mezz.jei.common.gui.elements.DrawableRecipeWidget;
import net.minecraft.client.gui.navigation.ScreenPosition;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.network.chat.Component;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class RecipeSlotExtrasTest {
    @Test void worktableDescriptionOnlyAppearsOverItsJeiTooltipArea() {
        var group = new WidgetGroup(null, 0, 0, 121, 35);
        var area = new DrawableRecipeWidget(new DrawableBlank(121, 11));
        area.setPosition(0, 2).setTooltip(Component.literal("Description"));
        RecipeSlotExtras.add(group, List.of(area), 121, 35);
        assertEquals(1, group.widgets.size());
        var overlay = group.widgets.get(0);
        assertTrue(overlay.getTooltip(20, 1).isEmpty());
        assertEquals(1, overlay.getTooltip(0, 2).size());
        assertEquals(1, overlay.getTooltip(120, 12).size());
        assertTrue(overlay.getTooltip(20, 13).isEmpty());
    }

    @Test void customMaterialWidgetGetsRelativeCoordinatesAndOnlyWithinItsBounds() {
        var group = new WidgetGroup(null, 0, 0, 132, 40);
        var amount = new IRecipeWidget() {
            @Override public ScreenPosition getPosition() { return new ScreenPosition(21, 11); }
            @Override public ScreenRectangle getScreenRectangle() { return new ScreenRectangle(getPosition(), 111, 9); }
            @Override public void getTooltip(ITooltipBuilder tooltip, double x, double y) {
                assertEquals(4, x);
                assertEquals(2, y);
                tooltip.add(Component.literal("Amount"));
            }
        };
        RecipeSlotExtras.add(group, List.of(amount), 132, 40);
        var overlay = group.widgets.get(0);
        assertTrue(overlay.getTooltip(20, 13).isEmpty());
        assertEquals(1, overlay.getTooltip(25, 13).size());
        assertTrue(overlay.getTooltip(25, 20).isEmpty());
    }

    @Test void noOverlayForEmptyLayout() {
        var group = new WidgetGroup(null, 0, 0, 132, 40);
        RecipeSlotExtras.add(group, List.of(), 132, 40);
        assertTrue(group.widgets.isEmpty());
    }
}
