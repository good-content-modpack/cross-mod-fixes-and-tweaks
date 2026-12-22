package com.bettercontent.bettercompatfixes.compat.emi;

import dev.emi.emi.api.EmiEntrypoint;
import dev.emi.emi.api.EmiPlugin;
import dev.emi.emi.api.EmiRegistry;
import dev.emi.emi.api.recipe.EmiCraftingRecipe;
import dev.emi.emi.api.stack.EmiIngredient;
import dev.emi.emi.api.stack.EmiStack;
import net.minecraft.client.Minecraft;
import net.minecraft.core.NonNullList;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.TransientCraftingContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;

/** A fixed example alongside Starcatcher's rotating EMI display, not a second server recipe. */
@EmiEntrypoint
public final class StarterRodEmiPlugin implements EmiPlugin {
    @Override public void register(EmiRegistry registry) {
        var level = Minecraft.getInstance().level;
        var id = new ResourceLocation("starcatcher", "starcatcher_rod");
        if (level == null || !(registry.getRecipeManager().byKey(id).orElse(null) instanceof CraftingRecipe recipe)) return;
        var hook = ForgeRegistries.ITEMS.getValue(new ResourceLocation("starcatcher", "wood_hook"));
        var bobber = ForgeRegistries.ITEMS.getValue(new ResourceLocation("starcatcher", "bobber"));
        if (hook == null || bobber == null) return;

        var stacks = NonNullList.of(ItemStack.EMPTY,
                ItemStack.EMPTY, ItemStack.EMPTY, new ItemStack(Items.STICK),
                ItemStack.EMPTY, new ItemStack(Items.STICK), new ItemStack(Items.STRING),
                new ItemStack(Items.STICK), new ItemStack(hook), new ItemStack(bobber));
        var grid = new TransientCraftingContainer(null, 3, 3, stacks);
        if (!recipe.matches(grid, level)) return;

        // Let Starcatcher attach the actual hook and bobber to the preview stack.
        var result = recipe.assemble(grid, level.registryAccess());
        if (result.isEmpty()) return;
        var inputs = new ArrayList<EmiIngredient>();
        for (int i = 0; i < grid.getContainerSize(); i++) inputs.add(EmiStack.of(grid.getItem(i)));
        registry.addRecipe(new EmiCraftingRecipe(inputs, EmiStack.of(result),
                new ResourceLocation("better_compat_fixes", "/crafting/starter_starcatcher_rod"), false));
    }
}
