package com.goodcontent.crossmodfixes.compat;

import com.goodcontent.crossmodfixes.BetterContentFixes;
import com.mojang.logging.LogUtils;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Supplier;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.Objects;
import java.util.stream.Stream;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.items.ItemStackHandler;
import net.minecraftforge.items.wrapper.RecipeWrapper;
import vectorwing.farmersdelight.common.crafting.CuttingBoardRecipe;
import vectorwing.farmersdelight.common.registry.ModRecipeTypes;

/** Vanilla held-use repeats this interaction, one offhand ingredient per use. */
@Mod.EventBusSubscriber(modid = BetterContentFixes.MOD_ID)
public final class OffhandCutting {
    private static final TagKey<Item> KNIVES = ItemTags.create(ResourceLocation.fromNamespaceAndPath("kaleidoscope_cookery", "kitchen_knife"));
    private static final ResourceLocation QUICK_KNIFE = ResourceLocation.fromNamespaceAndPath("kaleidoscope_cookery", "quick_knife");

    private OffhandCutting() {}

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void use(PlayerInteractEvent.RightClickItem event) {
        Player player = event.getEntity();
        if (event.getHand() != InteractionHand.MAIN_HAND || player.isSpectator()
                || !player.isAlive() || player.isUsingItem()) return;
        ItemStack tool = player.getMainHandItem();
        ItemStack input = player.getOffhandItem();
        if (tool.isEmpty() || input.isEmpty() || player.getCooldowns().isOnCooldown(tool.getItem())) return;

        RecipeWrapper board = board(input);
        Cut cut = find(player, tool, board);
        if (cut == null) return;

        // Claim both sides so vanilla doesn't follow through with offhand eating/placement.
        event.setCancellationResult(InteractionResult.sidedSuccess(player.level().isClientSide));
        event.setCanceled(true);
        if (player.level().isClientSide) {
            com.goodcontent.crossmodfixes.client.CuttingRenderer.start(player, tool, input);
            return;
        }

        List<ItemStack> outputs = new ArrayList<>(cut.roll().get());
        outputs.addAll(cut.recipe().getRemainingItems(board));
        // An unsuccessful chance roll still costs the input and tool wear.
        if (!player.getAbilities().instabuild) input.shrink(1);
        cut.wear().run();
        for (ItemStack result : outputs) {
            if (result.isEmpty()) continue;
            ItemStack stack = result.copy();
            player.getInventory().add(stack);
            if (!stack.isEmpty()) player.drop(stack, false);
        }
    }

    @SubscribeEvent
    public static void hint(ItemTooltipEvent event) {
        Player player = event.getEntity();
        if (player == null || event.getItemStack() != player.getOffhandItem() || player.getMainHandItem().isEmpty()) return;
        if (find(player, player.getMainHandItem(), board(event.getItemStack())) != null) {
            event.getToolTip().add(Component.translatableWithFallback("tooltip.cross_mod_fixes.offhand_cut",
                    "Hold right-click with your main-hand tool to cut one at a time").withStyle(ChatFormatting.GRAY));
        }
    }

    private static RecipeWrapper board(ItemStack input) {
        ItemStackHandler slot = new ItemStackHandler(1);
        slot.setStackInSlot(0, input.copyWithCount(1));
        return new RecipeWrapper(slot);
    }

    private record Cut(Recipe<RecipeWrapper> recipe, Supplier<List<ItemStack>> roll, Runnable wear) {}

    private static Cut find(Player player, ItemStack tool, RecipeWrapper board) {
        Cut fd = ModList.get().isLoaded("farmersdelight") ? Farmers.find(player, tool, board) : null;
        if (!tool.is(KNIVES) || !ModList.get().isLoaded("kaleidoscope_cookery") || Cookery.TYPE == null) return fd;
        var matches = player.level().getRecipeManager().getAllRecipesFor(Cookery.TYPE).stream()
                .filter(r -> r.matches(board, player.level()));
        return firstValid(matches, Recipe::getId, fd == null ? null : fd.recipe().getId(), fd,
                recipe -> chopping(player, tool, recipe));
    }

    static <R, C> C firstValid(Stream<R> candidates, Function<R, ResourceLocation> id, ResourceLocation fallbackId,
                               C fallback, Function<R, C> validate) {
        return candidates.filter(r -> fallbackId == null || id.apply(r).compareTo(fallbackId) < 0)
                .sorted(Comparator.comparing(id)).map(validate).filter(Objects::nonNull).findFirst().orElse(fallback);
    }

    static <T> boolean validFixedResults(List<T> results, Predicate<T> usable) {
        return results != null && results.stream().allMatch(Objects::nonNull) && results.stream().anyMatch(usable);
    }

    // KC 1.7 creates a RecipeType.simple singleton without registering it in RECIPE_TYPE.
    // Resolve it lazily, after registration. Its SingleItemRecipe accepts any Container.
    private static final class Cookery {
        static final RecipeType<Recipe<RecipeWrapper>> TYPE = resolve();

        @SuppressWarnings("unchecked")
        private static RecipeType<Recipe<RecipeWrapper>> resolve() {
            try {
                return (RecipeType<Recipe<RecipeWrapper>>) Class.forName("com.github.ysbbbbbb.kaleidoscopecookery.init.ModRecipes")
                        .getField("CHOPPING_BOARD_RECIPE").get(null);
            } catch (ReflectiveOperationException e) {
                LogUtils.getLogger().warn("Cannot resolve Cookery chopping board recipes", e);
                return null;
            }
        }
    }

    // KC is optional and not on the source fixture classpath. Its single-item recipe's vanilla
    // result only contains the first stack; use the native accessors for the entire batch.
    @SuppressWarnings("unchecked")
    private static Cut chopping(Player player, ItemStack tool, Recipe<RecipeWrapper> recipe) {
        try {
            Object raw = recipe.getClass().getMethod("getResults").invoke(recipe);
            Object cutCount = recipe.getClass().getMethod("getCutCount").invoke(recipe);
            if (!(raw instanceof List<?> entries) || !entries.stream().allMatch(ItemStack.class::isInstance)
                    || !(cutCount instanceof Integer cuts) || cuts < 1 || cuts > 1024) return null;
            List<ItemStack> results = (List<ItemStack>) entries;
            if (!validFixedResults(results, stack -> !stack.isEmpty())) return null;
            var quick = BuiltInRegistries.ENCHANTMENT.get(QUICK_KNIFE);
            int level = quick == null ? 0 : Math.min(quick.getMaxLevel(), Math.max(0, tool.getEnchantmentLevel(quick)));
            // Each stroke advances 2^level stages. KC also rolls wear on the collection click.
            int strokes = 1 + ((cuts - 1) >> level);
            return new Cut(recipe, () -> results, () -> {
                for (int i = 0; i <= strokes && !tool.isEmpty(); i++) {
                    if (player.getRandom().nextDouble() < 0.25) damage(player, tool);
                }
            });
        } catch (ReflectiveOperationException e) {
            LogUtils.getLogger().warn("Cannot read chopping recipe {}", recipe.getId(), e);
            return null;
        }
    }

    private static void damage(Player player, ItemStack tool) {
        tool.hurtAndBreak(1, player, p -> p.broadcastBreakEvent(InteractionHand.MAIN_HAND));
    }

    // Keep FD linkage out of the event subscriber when the provider is absent.
    private static final class Farmers {
        static Cut find(Player player, ItemStack tool, RecipeWrapper board) {
            return player.level().getRecipeManager().getAllRecipesFor(ModRecipeTypes.CUTTING.get()).stream()
                    .filter(r -> r.matches(board, player.level()) && r.getTool().test(tool))
                    .min(Comparator.comparing(CuttingBoardRecipe::getId))
                    .map(r -> new Cut(r, () -> r.rollResults(player.getRandom(),
                            EnchantmentHelper.getTagEnchantmentLevel(Enchantments.BLOCK_FORTUNE, tool), board),
                            () -> damage(player, tool))).orElse(null);
        }
    }
}
