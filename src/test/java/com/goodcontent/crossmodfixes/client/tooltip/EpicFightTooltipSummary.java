package com.goodcontent.crossmodfixes.client.tooltip;

import com.goodcontent.crossmodfixes.mixin.tooltip.CapabilityItemTooltipAccessor;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.item.ItemStack;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.capabilities.item.Style;
import yesman.epicfight.world.capabilities.item.CapabilityItem.Styles;
import static com.goodcontent.crossmodfixes.client.tooltip.ToolTooltipRenderer.*;

/** Uses a detached stack and raw item profile maps; never invokes a player style getter or skill tooltip. */
final class EpicFightTooltipSummary {
    private EpicFightTooltipSummary() {}
    static void contribute(ItemStack detached, List<Component> stats, List<Component> actions, List<ToolTooltipEffect> effects) {
        var base = EpicFightCapabilities.getItemStackCapability(detached);
        if (base == null) return;
        var capability = base.getResult(detached);
        if (capability == null || capability.isEmpty()) return;
        Set<Style> knownStyles = new HashSet<>();
        if (capability instanceof CapabilityItemTooltipAccessor accessor) {
            var profiles = accessor.goodcontent$tooltipAttributes();
            knownStyles.addAll(profiles.keySet());
            Style defaultStyle = capability.canBePlacedOffhand() ? Styles.ONE_HAND : Styles.TWO_HAND;
            var common = profiles.getOrDefault(Styles.COMMON, Map.of());
            var attributes = merge(common, profiles.getOrDefault(defaultStyle, Map.of()));
            var facts = displayedStats(attributes);
            if (!facts.isEmpty()) stats.add(row(facts.toArray(Component[]::new)));
            for (var entry : profiles.entrySet()) {
                if (entry.getKey() == Styles.COMMON || entry.getKey() == defaultStyle) continue;
                var distinctProfile = merge(common, entry.getValue());
                if (!distinctProfile.isEmpty() && !equalValues(attributes, distinctProfile)) {
                    var alternatives = displayedStats(distinctProfile);
                    effects.add(new ToolTooltipEffect("epicfight:style_stats:" + entry.getKey(), Set.of("combat"),
                            ToolTooltipEffect.Category.CONDITIONAL, Component.translatableWithFallback("tooltip.cross_mod_fixes.style_attributes",
                            "%s style: %s", styleLabel(entry.getKey()), row(alternatives.toArray(Component[]::new))), false));
                }
            }
        }
        var actionCapability = capability;
        if (capability instanceof TinkerWeaponTooltipAccess tinker) {
            var delegated = tinker.goodcontent$tooltipDelegatedWeapon();
            if (delegated != null) actionCapability = delegated;
        }
        if (actionCapability instanceof InnateTooltipAccess accessor) {
            var skills = new java.util.TreeMap<String, List<Style>>();
            var innates = accessor.goodcontent$tooltipInnates();
            knownStyles.addAll(innates.keySet());
            knownStyles.remove(Styles.COMMON);
            innates.entrySet().stream().sorted(Comparator.comparing(e -> e.getKey().toString())).forEach(e -> {
                var skill = e.getValue().apply(detached);
                if (skill != null) skills.computeIfAbsent(skill.getRegistryName().toString(), id -> new ArrayList<>()).add(e.getKey());
            });
            skills.forEach((id, styles) -> {
                var descriptions = ToolTooltipCatalogue.current().actions().get("skill:" + id);
                Component description;
                if (descriptions == null) {
                    ToolTooltipCatalogue.warnOnce("innate skill " + id, null);
                    description = Component.translatable("skill." + id.replace(':', '.'));
                } else description = row(descriptions.stream().map(f -> ToolTooltipSummaryProvider.fragmentText(f, 1)).toArray(Component[]::new));
                if (styleRestricted(styles, knownStyles)) {
                    var styleNames = Component.empty();
                    for (var style : styles) {
                        if (!styleNames.getSiblings().isEmpty()) styleNames.append(" / ");
                        styleNames.append(styleLabel(style));
                    }
                    description = Component.translatableWithFallback("tooltip.cross_mod_fixes.innate_style", "%s style innate: %s", styleNames, description);
                } else description = Component.translatableWithFallback("tooltip.cross_mod_fixes.innate", "Innate: %s", description);
                actions.add(description);
            });
        }
    }
    static <K, V> Map<K, V> merge(Map<K, V> common, Map<K, V> style) {
        var profile = new LinkedHashMap<>(common);
        profile.putAll(style);
        return profile;
    }

    static boolean equalValues(Map<Attribute, AttributeModifier> a, Map<Attribute, AttributeModifier> b) {
        if (!a.keySet().equals(b.keySet())) return false;
        return a.entrySet().stream().allMatch(e -> {
            var other = b.get(e.getKey());
            return e.getValue().getOperation() == other.getOperation()
                    && Double.compare(e.getValue().getAmount(), other.getAmount()) == 0;
        });
    }

    static boolean styleRestricted(List<Style> available, Set<Style> variants) {
        return !available.contains(Styles.COMMON) && (variants.size() < 2 || !available.containsAll(variants));
    }

    private static List<Component> displayedStats(Map<Attribute, AttributeModifier> profile) {
        return profile.entrySet().stream().sorted(Comparator.comparing(e -> e.getKey().getDescriptionId())).map(e -> {
            var key = e.getKey();
            var value = e.getValue();
            double total = key.sanitizeValue(IntrinsicAttributeMath.apply(key.getDefaultValue(), List.of(
                    new IntrinsicAttributeMath.Contribution(value.getId(), value.getAmount(), value.getOperation().toValue()))));
            // The capability already incorporates EpicFightPartStatModifier.
            return (Component) Component.translatableWithFallback("tooltip.cross_mod_fixes.attribute", "%s %s",
                    Component.translatable(key.getDescriptionId()), number(total));
        }).toList();
    }

    private static Component styleLabel(Style style) {
        String id = style.toString().toLowerCase(java.util.Locale.ROOT);
        return Component.translatableWithFallback("tooltip.cross_mod_fixes.style." + id, id.replace('_', ' '));
    }
}
