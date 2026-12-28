package com.goodcontent.crossmodfixes.gametest;

import com.goodcontent.crossmodfixes.BetterContentFixes;
import com.goodcontent.crossmodfixes.compat.tconstruct.TconLoginToolSync;
import com.goodcontent.crossmodfixes.compat.tconstruct.polymorph.CraftingStationOutputSlot;
import com.illusivesoulworks.polymorph.api.PolymorphApi;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.ShapelessRecipe;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.registries.ForgeRegistries;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;
import slimeknights.tconstruct.tables.block.entity.table.CraftingStationBlockEntity;

@PrefixGameTestTemplate(false)
public final class TconCompatGameTests {
    private static final ResourceLocation PICKAXE = new ResourceLocation("tconstruct", "pickaxe");
    private static final ResourceLocation CRAFTING_STATION =
            new ResourceLocation("tconstruct", "crafting_station");
    private static final ResourceLocation FIRST_CONFLICT =
            new ResourceLocation(BetterContentFixes.MOD_ID, "gametest_station_first");
    private static final ResourceLocation SECOND_CONFLICT =
            new ResourceLocation(BetterContentFixes.MOD_ID, "gametest_station_second");

    private TconCompatGameTests() {
    }

    @GameTest(templateNamespace = BetterContentFixes.MOD_ID, template = "empty")
    public static void loginRebuildPreservesOwnedToolData(final GameTestHelper helper) {
        final Item item = ForgeRegistries.ITEMS.getValue(PICKAXE);
        if (item == null || item == Items.AIR) {
            helper.fail("Missing required TConstruct pickaxe");
            return;
        }

        helper.assertTrue(
                !TconLoginToolSync.rebuildStack(new ItemStack(Items.IRON_PICKAXE)),
                "Non-TCon tools must not be changed");
        var template = new ItemStack(item);
        // A damageable item may start with Damage=0. Cover both the native
        // constructor state and a genuinely tagless template.
        var freshBytes = template.save(new CompoundTag());
        helper.assertTrue(!TconLoginToolSync.rebuildStack(template)
                && freshBytes.equals(template.save(new CompoundTag())), "Fresh TCon tool changed during login");
        if (template.getTag() != null) {
            for (String key : java.util.Set.copyOf(template.getTag().getAllKeys())) template.removeTagKey(key);
        }
        helper.assertTrue(template.getTag() == null, "Could not prepare tagless template");
        var templateBytes = template.save(new CompoundTag());
        helper.assertTrue(!TconLoginToolSync.rebuildStack(template), "Unmaterialized TCon templates must not be changed");
        helper.assertTrue(template.getTag() == null && templateBytes.equals(template.save(new CompoundTag())),
                "An unmaterialized template must stay tagless and serialize identically");

        final ItemStack stack = new ItemStack(item);
        final CompoundTag tag = new CompoundTag();
        final ListTag materials = new ListTag();
        materials.add(StringTag.valueOf("tconstruct:copper"));
        materials.add(StringTag.valueOf("tconstruct:wood"));
        materials.add(StringTag.valueOf("tconstruct:wood"));
        tag.put(ToolStack.TAG_MATERIALS, materials.copy());
        tag.putBoolean(ToolStack.TAG_BROKEN, false);
        tag.putInt("cross_mod_fixes:test_marker", 42);
        final CompoundTag staleStats = new CompoundTag();
        staleStats.putFloat("tconstruct:durability", 1.0F);
        tag.put("tic_stats", staleStats);
        stack.setTag(tag);
        // Simulate the persisted player-owned damage after normal item-tag validation.
        stack.getOrCreateTag().putInt("Damage", 7);

        helper.assertTrue(TconLoginToolSync.rebuildStack(stack), "Materialized TCon tool must rebuild");
        final CompoundTag rebuilt = stack.getTag();
        helper.assertTrue(rebuilt != null, "Rebuilt tool must retain NBT");
        helper.assertTrue(
                rebuilt.getInt("Damage") == 7,
                "Rebuild must preserve current damage (observed " + rebuilt.getInt("Damage") + ")");
        helper.assertTrue(!rebuilt.getBoolean(ToolStack.TAG_BROKEN), "Rebuild must preserve usable state");
        helper.assertTrue(
                rebuilt.getInt("cross_mod_fixes:test_marker") == 42,
                "Rebuild must preserve unrelated root data");
        helper.assertTrue(
                rebuilt.getList(ToolStack.TAG_MATERIALS, Tag.TAG_STRING).equals(materials),
                "Rebuild must preserve authored materials");
        helper.assertTrue(
                rebuilt.getCompound("tic_stats").getFloat("tconstruct:durability") > 1.0F,
                "Rebuild must replace stale durability with current server stats");
        final ItemStack overdrawn = stack.copy();
        final int max = ToolStack.from(stack).getStats().getInt(slimeknights.tconstruct.library.tools.stat.ToolStats.DURABILITY);
        overdrawn.getOrCreateTag().putInt(ToolStack.TAG_DAMAGE, max + 100);
        helper.assertTrue(TconLoginToolSync.rebuildStack(overdrawn), "Overdrawn owned tool must still rebuild");
        final CompoundTag normalized = overdrawn.getOrCreateTag();
        helper.assertTrue(normalized.getInt(ToolStack.TAG_DAMAGE) == max && normalized.getBoolean(ToolStack.TAG_BROKEN),
                "Reduced durability must persist TCon's clamped damage and broken state together");
        helper.assertTrue(normalized.getInt("cross_mod_fixes:test_marker") == 42, "Normalization cannot discard owned tool data");
        if (net.minecraftforge.fml.ModList.get().isLoaded("pneumaticcraft")) {
            assertUnresolvedJackhammerHeadIsRecoverable(helper);
        }
        helper.succeed();
    }

    private static void assertUnresolvedJackhammerHeadIsRecoverable(GameTestHelper helper) {
        var headItem = (slimeknights.tconstruct.library.tools.part.ToolPartItem)
                ForgeRegistries.ITEMS.getValue(com.goodcontent.crossmodfixes.compat.pneumaticcraft.TconJackhammerHeadPolicy.PICK_HEAD_ID);
        var head = headItem.setMaterialForced(new ItemStack(headItem),
                slimeknights.tconstruct.library.materials.definition.MaterialVariantId.parse("cross_mod_fixes:unavailable_test_material"));
        var wearKey = com.goodcontent.crossmodfixes.compat.pneumaticcraft.TconJackhammerHeadPolicy.PART_WEAR_TAG;
        var headKey = com.goodcontent.crossmodfixes.compat.pneumaticcraft.TconJackhammerHeadPolicy.JACKHAMMER_HEAD_TAG;
        head.getOrCreateTag().putInt(wearKey, 13);
        helper.assertFalse(com.goodcontent.crossmodfixes.compat.pneumaticcraft.TconJackhammerHeadPolicy.isSupportedHead(head),
                "Fixture must have an unresolved material");
        var jackhammer = (me.desht.pneumaticcraft.common.item.JackHammerItem)
                ForgeRegistries.ITEMS.getValue(new ResourceLocation("pneumaticcraft", "jackhammer"));
        var hammer = new ItemStack(jackhammer);
        hammer.getOrCreateTag().put(headKey, head.save(new CompoundTag()));
        hammer.getOrCreateTag().putString("DrillBit", "DIAMOND");
        var handler = me.desht.pneumaticcraft.common.item.JackHammerItem.getDrillBitHandler(hammer);
        helper.assertTrue(handler.getStackInSlot(0).is(headItem), "Unresolved physical head must still load in the slot");
        helper.assertTrue(jackhammer.getDrillBit(hammer) == me.desht.pneumaticcraft.common.item.DrillBitItem.DrillBitType.NONE,
                "Unresolved material must not confer mining or expose a synthesized vanilla bit");
        handler.save();
        var reopened = ItemStack.of(hammer.save(new CompoundTag()));
        handler = me.desht.pneumaticcraft.common.item.JackHammerItem.getDrillBitHandler(reopened);
        var removed = handler.extractItem(0, 1, false);
        helper.assertTrue(removed.is(headItem) && removed.getOrCreateTag().getInt(wearKey) == 13,
                "Saved unresolved head must be extractable with its original wear");
        handler.save();
        helper.assertFalse(reopened.getOrCreateTag().contains(headKey), "Explicit head removal must clear the serialized slot");
    }

    @GameTest(templateNamespace = BetterContentFixes.MOD_ID, template = "empty")
    public static void craftingStationSelectionIsPerPlayerAndPersists(final GameTestHelper helper) {
        final Block stationBlock = ForgeRegistries.BLOCKS.getValue(CRAFTING_STATION);
        if (stationBlock == null || stationBlock == Blocks.AIR) {
            helper.fail("Missing required TConstruct crafting station");
            return;
        }

        final BlockPos relativePos = new BlockPos(2, 2, 2);
        helper.setBlock(relativePos, stationBlock.defaultBlockState());
        final BlockEntity blockEntity = helper.getLevel().getBlockEntity(helper.absolutePos(relativePos));
        if (!(blockEntity instanceof CraftingStationBlockEntity station)) {
            helper.fail("TConstruct crafting station did not create its block entity");
            return;
        }
        final CraftingRecipe first = shapeless(FIRST_CONFLICT, Items.DIRT, Items.APPLE);
        final CraftingRecipe second = shapeless(SECOND_CONFLICT, Items.DIRT, Items.DIAMOND);
        // Polymorph's server-player sync sends an S2C packet, while GameTest's mock server
        // player deliberately has no network channel. These plain GameTest players retain the
        // player capability used by the selection and persistence assertions without that IO.
        final var firstPlayer = helper.makeMockPlayer();
        final var secondPlayer = helper.makeMockPlayer();
        final var firstData = PolymorphApi.common().getRecipeData(firstPlayer).orElse(null);
        final var secondData = PolymorphApi.common().getRecipeData(secondPlayer).orElse(null);
        if (firstData == null || secondData == null) {
            helper.fail("Polymorph player recipe capability is unavailable");
            return;
        }

        firstData.selectRecipe(first);
        secondData.selectRecipe(second);
        helper.assertTrue(firstData.getSelectedRecipe().filter(recipe -> recipe.getId().equals(FIRST_CONFLICT)).isPresent(),
                "First player's selected recipe must remain separate");
        helper.assertTrue(secondData.getSelectedRecipe().filter(recipe -> recipe.getId().equals(SECOND_CONFLICT)).isPresent(),
                "Second player's selected recipe must remain separate");
        helper.assertTrue(firstData.writeNBT().contains("SelectedRecipe"),
                "Player-selected recipe must be serialized for reconnect persistence");
        helper.succeed();
    }

    @GameTest(templateNamespace = BetterContentFixes.MOD_ID, template = "empty")
    public static void craftingStationOutputUsesInventoryContract(final GameTestHelper helper) {
        final Block stationBlock = ForgeRegistries.BLOCKS.getValue(CRAFTING_STATION);
        if (stationBlock == null || stationBlock == Blocks.AIR) {
            helper.fail("Missing required TConstruct crafting station");
            return;
        }

        final BlockPos relativePos = new BlockPos(2, 2, 2);
        helper.setBlock(relativePos, stationBlock.defaultBlockState());
        final BlockEntity blockEntity = helper.getLevel().getBlockEntity(helper.absolutePos(relativePos));
        if (!(blockEntity instanceof CraftingStationBlockEntity station)) {
            helper.fail("TConstruct crafting station did not create its block entity");
            return;
        }

        final var distractor = new net.minecraft.world.SimpleContainer(1);
        final var expected = new net.minecraft.world.inventory.Slot(
                station.getCraftingResult(), 0, 124, 35);
        final var output = CraftingStationOutputSlot.find(
                java.util.List.of(
                        new net.minecraft.world.inventory.Slot(distractor, 0, 0, 0),
                        expected),
                station.getCraftingResult());
        helper.assertTrue(output != null, "Crafting station output must be discoverable");
        helper.assertTrue(
                output.container == station.getCraftingResult() && output.getContainerSlot() == 0,
                "Polymorph output must be identified by the station result-container contract");
        helper.succeed();
    }

    private static CraftingRecipe shapeless(
            final ResourceLocation recipeId,
            final Item ingredient,
            final Item result
    ) {
        return new ShapelessRecipe(
                recipeId,
                "",
                CraftingBookCategory.MISC,
                new ItemStack(result),
                NonNullList.of(Ingredient.EMPTY, Ingredient.of(ingredient)));
    }
}
