package com.goodcontent.crossmodfixes.compat;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionUtils;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.p3pp3rf1y.sophisticatedbackpacks.backpack.BackpackItem;
import top.theillusivec4.curios.api.event.CurioEquipEvent;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.SlotContext;
import top.theillusivec4.curios.api.SlotResult;

import java.util.Map;
import java.util.Set;
import java.util.function.BooleanSupplier;

/** One functional slot per approved type, with legacy item tags mapped by physical placement. */
public final class CuriosSlotPolicy {
    private static final Map<String, Set<String>> SOURCE_TAGS = Map.ofEntries(
            Map.entry("head", Set.of("head")),
            Map.entry("necklace", Set.of("necklace")),
            Map.entry("body", Set.of("body", "brooch", "living_armour_socket")),
            Map.entry("hands", Set.of("hands", "bracelet")),
            Map.entry("belt", Set.of("belt", "bundle", "waist")),
            Map.entry("feet", Set.of("feet")),
            Map.entry("ring", Set.of("ring", "rings")),
            Map.entry("charm", Set.of("charm", "rune", "talisman", "an_focus", "curio")),
            Map.entry("back", Set.of("back")),
            Map.entry("hook", Set.of("hook")),
            Map.entry("water", Set.of("water"))
    );

    private CuriosSlotPolicy() {}

    private static boolean tagged(ItemStack stack, String slot) {
        TagKey<Item> tag = TagKey.create(Registries.ITEM, new ResourceLocation("curios", slot));
        return stack.is(tag);
    }

    @SubscribeEvent
    public static void onEquip(CurioEquipEvent event) {
        if (!preserveNativeAdmission(true, event.getSlotContext(), event.getStack())) event.setResult(Event.Result.DENY);
    }

    public static boolean preserveNativeAdmission(boolean nativeResult, SlotContext context, ItemStack stack) {
        if (!(context.entity() instanceof Player)) return nativeResult;
        return ordinaryPlacement(nativeResult, context.index(), context.cosmetic(), () -> valid(context, stack));
    }

    static boolean ordinaryPlacement(boolean nativeResult, int index, boolean cosmetic, BooleanSupplier valid) {
        return nativeResult && index == 0 && !cosmetic && valid.getAsBoolean();
    }

    public static boolean valid(SlotContext context, ItemStack stack) {
        String slot = context.identifier();
        if (stack.isEmpty()) return false;
        if (stack.getItem() instanceof BackpackItem) return slot.equals("better_backpack");
        if (slot.equals("better_backpack")) return false;
        // The provider owns both admission and consumption. Consult its native predicate without
        // re-entering CuriosApi.isStackValid (which would post this event recursively).
        if (slot.equals("empty_bottle") || slot.equals("water")) {
            var predicate = CuriosApi.getCurioPredicate(new ResourceLocation("water_collection",
                    slot.equals("water") ? "water_bottle" : "empty_bottle"));
            if (predicate.isPresent()) return predicate.get().test(new SlotResult(context, stack));
            // Keep the established narrow fallback when Drinking Water is absent.
            return slot.equals("empty_bottle") ? stack.is(Items.GLASS_BOTTLE)
                    : stack.is(Items.POTION) && PotionUtils.getPotion(stack) == Potions.WATER;
        }
        Set<String> tags = SOURCE_TAGS.get(slot);
        if (tags == null) return false;
        // Generic Curios items occupy the charm slot only. Specific placement wins over
        // the catch-all curio tag so it cannot bypass an accessory choice.
        boolean specificallyTagged = SOURCE_TAGS.values().stream()
                .flatMap(Set::stream).filter(source -> !source.equals("curio"))
                .anyMatch(source -> tagged(stack, source));
        return tags.stream().filter(source -> !source.equals("curio"))
                .anyMatch(source -> tagged(stack, source))
                || slot.equals("charm") && !specificallyTagged && tagged(stack, "curio");
    }
}
