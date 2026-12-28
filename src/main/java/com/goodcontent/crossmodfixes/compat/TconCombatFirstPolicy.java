package com.goodcontent.crossmodfixes.compat;

import com.goodcontent.crossmodfixes.BetterContentFixes;
import com.goodcontent.crossmodfixes.compat.epicfight.StyleCatalogue;
import com.goodcontent.crossmodfixes.compat.tconcombat.TconCombatFirstIntegration;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.fml.ModList;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.capabilities.item.CapabilityItem.WeaponCategories;

/** Shared by client routing and Forge block events. Never cache a stack or a tag across reloads. */
public final class TconCombatFirstPolicy {
    private static final TagKey<Item> COMBAT_FIRST = tag("combat_first");
    public static final TagKey<Item> ADAPTIVE_TOOLS = tag("adaptive_tools");

    private TconCombatFirstPolicy() {}

    private static TagKey<Item> tag(String path) {
        return TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(BetterContentFixes.MOD_ID, path));
    }

    public static boolean deniesBlockAttack(Player player) {
        if (player == null) return false;
        var mods = ModList.get();
        if (mods == null) return false;
        var main = player.getMainHandItem();
        boolean epic = mods.isLoaded("epicfight");
        var leader = epic ? Epic.leadingStack(player, main) : main;
        // Vanilla always mines with the physical main hand. A different combat leader
        // can also deny mining, but cannot permit a combat-first main hand to mine.
        for (int hand = 0; hand < (main == leader ? 1 : 2); hand++) {
            var stack = hand == 0 ? main : leader;
            if (stack.isEmpty() || stack.is(ADAPTIVE_TOOLS)) continue;
            if (stack.is(COMBAT_FIRST)) return true;
            if (!epic) return false;
            // Standalone Tinkers installations may not supply the pack's catalogue tags.
            if (mods.isLoaded("tconstruct") && TconCombatFirstIntegration.isModifiable(stack)) {
                if (TconCombatFirstIntegration.deniesBlockAttack(stack)) return true;
            } else if (Epic.meleeWeapon(stack)) return true;
        }
        return false;
    }

    private static final class Epic {
        static ItemStack leadingStack(Player player, ItemStack main) {
            if (player.getOffhandItem().isEmpty()) return main;
            var patch = EpicFightCapabilities.getPlayerPatch(player);
            return patch != null && patch.isEpicFightMode() && patch.isMirrorMode() ? player.getOffhandItem() : main;
        }

        static boolean meleeWeapon(ItemStack stack) {
            var capability = EpicFightCapabilities.getItemStackCapability(stack);
            if (capability == null) return false;
            capability = capability.getResult(stack);
            if (!StyleCatalogue.melee(capability) || capability.isEmpty()) return false;
            var category = capability.getWeaponCategory();
            // EF gives harvesting implements melee combos too. They must still mine normally.
            return category != WeaponCategories.NOT_WEAPON && category != WeaponCategories.AXE
                    && category != WeaponCategories.HOE && category != WeaponCategories.SHOVEL
                    && category != WeaponCategories.PICKAXE && category != WeaponCategories.SHIELD
                    && category != WeaponCategories.BOW && category != WeaponCategories.CROSSBOW;
        }
    }
}
