package com.goodcontent.crossmodfixes.client.tooltip;

import com.google.gson.JsonParser;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.RangedAttribute;
import org.junit.jupiter.api.Test;
import yesman.epicfight.world.capabilities.item.CapabilityItem.Styles;
import static org.junit.jupiter.api.Assertions.*;

class TooltipFixtureBoundaryTest {
    @Test void roundedZeroDoesNotDisplayASign() {
        assertEquals("0", ToolTooltipRenderer.number(-0.0049));
        assertEquals("0", ToolTooltipRenderer.number(0.0049));
        assertEquals("-0.01", ToolTooltipRenderer.number(-0.0051));
        assertEquals("0.01", ToolTooltipRenderer.number(0.0051));
    }

    @Test void catalogueRejectsTruncatedAndCoercedVersions() {
        for (String schema : List.of("1.5", "\"1\"", "true")) {
            var bad = JsonParser.parseString("{\"schema\":" + schema + ",\"actions\":{},\"modifiers\":{}}");
            assertThrows(IllegalArgumentException.class, () -> ToolTooltipCatalogue.parse(bad.getAsJsonObject()));
        }
    }

    @Test void copyDetachesNestedSnapshotAndEffectComponentsOnInputAndOutput() {
        var child = Component.literal("child");
        var input = Component.literal("parent ").append(child);
        var effect = new ToolTooltipEffect("demo", Set.of(), ToolTooltipEffect.Category.BEHAVIOR, input, false);
        var snapshot = new ToolTooltipSnapshot(input, Set.of(), List.of(input), List.of(), List.of(), List.of(effect), List.of());
        child.append(" input mutation");
        for (var row : List.of(snapshot.name(), snapshot.state().get(0), effect.text())) {
            assertEquals("parent child", row.getString());
            ((MutableComponent) row.getSiblings().get(0)).append(" output mutation");
        }
        for (var row : List.of(snapshot.name(), snapshot.state().get(0), effect.text())) {
            assertEquals("parent child", row.getString());
        }
    }

    @Test void compareMergedStyleProfilesByAmountsAndOperationsNotUuids() {
        var damage = new RangedAttribute("damage", 1, 0, 10);
        var speed = new RangedAttribute("speed", 1, 0, 10);
        var id = UUID.randomUUID();
        Map<net.minecraft.world.entity.ai.attributes.Attribute, AttributeModifier> common = Map.of(speed,
                new AttributeModifier("speed", 1.0, AttributeModifier.Operation.ADDITION));
        var base = EpicFightTooltipSummary.merge(common, Map.of(damage,
                new AttributeModifier(id, "damage", 1.0, AttributeModifier.Operation.ADDITION)));
        var same = EpicFightTooltipSummary.merge(common, Map.of(damage,
                new AttributeModifier("other id", 1.0, AttributeModifier.Operation.ADDITION)));
        var different = EpicFightTooltipSummary.merge(common, Map.of(damage,
                new AttributeModifier(id, "damage", 2.0, AttributeModifier.Operation.ADDITION)));
        var differentOperation = EpicFightTooltipSummary.merge(common, Map.of(damage,
                new AttributeModifier(id, "damage", 1.0, AttributeModifier.Operation.MULTIPLY_BASE)));
        assertTrue(EpicFightTooltipSummary.equalValues(base, same));
        assertFalse(EpicFightTooltipSummary.equalValues(base, different));
        assertFalse(EpicFightTooltipSummary.equalValues(base, differentOperation));
    }

    @Test void oneSkillWithAbsentOtherHandRequiresStyleLabel() {
        var hands = Set.<yesman.epicfight.world.capabilities.item.Style>of(Styles.ONE_HAND, Styles.TWO_HAND);
        assertTrue(EpicFightTooltipSummary.styleRestricted(List.of(Styles.ONE_HAND), hands));
        assertFalse(EpicFightTooltipSummary.styleRestricted(List.of(Styles.ONE_HAND, Styles.TWO_HAND), hands));
        assertFalse(EpicFightTooltipSummary.styleRestricted(List.of(Styles.COMMON), hands));
    }
}
