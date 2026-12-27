package com.goodcontent.crossmodfixes.compat.emi;

import com.goodcontent.crossmodfixes.compat.tconstruct.polymorph.CraftingStationOutputSlot;
import dev.emi.emi.api.EmiEntrypoint;
import dev.emi.emi.api.EmiPlugin;
import dev.emi.emi.api.EmiRegistry;
import dev.emi.emi.api.recipe.EmiRecipe;
import dev.emi.emi.api.recipe.VanillaEmiRecipeCategories;
import dev.emi.emi.api.recipe.handler.StandardRecipeHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.world.inventory.Slot;
import net.minecraftforge.fml.ModList;
import slimeknights.tconstruct.tables.TinkerTables;
import slimeknights.tconstruct.tables.menu.CraftingStationContainerMenu;

import java.util.ArrayList;
import java.util.List;

@EmiEntrypoint
public final class CraftingStationEmiPlugin implements EmiPlugin {
    @Override public void register(EmiRegistry registry) {
        if (ModList.get().isLoaded("tconstruct")) Handler.register(registry);
    }

    private static final class Handler implements StandardRecipeHandler<CraftingStationContainerMenu> {
        static void register(EmiRegistry registry) {
            registry.addRecipeHandler(TinkerTables.craftingStationContainer.get(), new Handler());
        }

        @Override public boolean supportsRecipe(EmiRecipe recipe) {
            return recipe.getCategory() == VanillaEmiRecipeCategories.CRAFTING
                    && recipe.supportsRecipeTree() && recipe.getInputs().size() <= 9;
        }

        @Override public List<Slot> getCraftingSlots(CraftingStationContainerMenu menu) {
            return grid(menu.slots);
        }

        @Override public Slot getOutputSlot(CraftingStationContainerMenu menu) {
            return CraftingStationOutputSlot.find(menu);
        }

        @Override public List<Slot> getInputSources(CraftingStationContainerMenu menu) {
            var player = Minecraft.getInstance().player;
            return sources(menu.slots, slot -> player != null && slot.hasItem() && slot.allowModification(player));
        }
    }

    // TCon omits the entire station when its block entity is missing. Never fill player slots as a grid.
    static List<Slot> grid(List<Slot> slots) {
        return slots.size() >= 46 ? slots.subList(0, 9) : List.of();
    }

    static List<Slot> sources(List<Slot> slots, java.util.function.Predicate<Slot> usableStorage) {
        if (slots.size() < 46) return List.of();
        // Match TCon's transfer order: reuse grid items, then player inventory, then attached storage.
        int playerStart = slots.size() - 36;
        var sources = new ArrayList<>(grid(slots));
        sources.addAll(slots.subList(playerStart, slots.size()));
        for (int i = 10; i < playerStart; i++) {
            Slot slot = slots.get(i);
            if (usableStorage.test(slot)) sources.add(slot);
        }
        return sources;
    }
}
