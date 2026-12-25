package com.goodcontent.crossmodfixes.gametest;

import com.goodcontent.crossmodfixes.BetterContentFixes;
import com.goodcontent.crossmodfixes.compat.TconCombatFirstEvents;
import com.goodcontent.crossmodfixes.compat.TconCombatFirstPolicy;
import com.goodcontent.crossmodfixes.compat.epicfight.StyleCatalogue;
import com.goodcontent.crossmodfixes.compat.epicfight.StyleCombat;
import com.goodcontent.crossmodfixes.compat.epicfight.StyleDiscovery;
import com.goodcontent.crossmodfixes.compat.epicfight.StyleState;
import com.goodcontent.crossmodfixes.compat.tconcombat.TconCombatFirstIntegration;
import com.mojang.authlib.GameProfile;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.event.RegisterGameTestsEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.registries.ForgeRegistries;
import slimeknights.tconstruct.library.modifiers.ModifierId;
import slimeknights.tconstruct.library.modifiers.ModifierManager;
import slimeknights.tconstruct.library.recipe.modifiers.ModifierRecipeLookup;
import slimeknights.tconstruct.library.tools.definition.ToolDefinitionData;
import slimeknights.tconstruct.library.tools.definition.module.ToolHooks;
import slimeknights.tconstruct.library.tools.helper.ToolBuildHandler;
import slimeknights.tconstruct.library.tools.item.IModifiable;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;

/** Nonshipping server behavior only. This is NOT client input/animation acceptance. */
@Mod.EventBusSubscriber(modid = BetterContentFixes.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD)
@PrefixGameTestTemplate(false)
public final class TconCombatFirstGameTests {
    private TconCombatFirstGameTests() {}

    @SubscribeEvent
    public static void register(RegisterGameTestsEvent event) {
        if (Boolean.getBoolean("cross_mod_fixes.tconCombatFirstFixture")
                && ModList.get().isLoaded("tconstruct") && ModList.get().isLoaded("epicfight"))
            event.register(TconCombatFirstGameTests.class);
    }

    @GameTest(templateNamespace = BetterContentFixes.MOD_ID, template = "empty")
    public static void loadedCapabilitiesAndDefinitionsDrivePolicy(GameTestHelper helper) {
        int protectedCount = 0;
        int miningCount = 0;
        for (var item : ForgeRegistries.ITEMS.getValues()) {
            if (!(item instanceof IModifiable tool) || !tool.getToolDefinition().isDataLoaded()) continue;
            var stack = ToolBuildHandler.buildItemRandomMaterials(tool, RandomSource.create(481));
            var capability = EpicFightCapabilities.getItemStackCapability(stack);
            if (capability != null) capability = capability.getResult(stack);
            boolean mining = tool.getToolDefinition().getData().getHooks().hasHook(ToolHooks.IS_EFFECTIVE);
            boolean expected = !mining && capability != null && !capability.isEmpty();
            helper.assertTrue(TconCombatFirstIntegration.deniesBlockAttack(stack) == expected,
                    "Wrong loaded eligibility: " + ForgeRegistries.ITEMS.getKey(item));
            if (expected) {
                protectedCount++;
                // Neither raw material/broken metadata nor definition mining speed changes the category.
                stack.getOrCreateTag().putBoolean("tic_broken", true);
                helper.assertTrue(TconCombatFirstIntegration.deniesBlockAttack(stack), "Broken status changed category");
            }
            if (mining) miningCount++;
        }
        helper.assertTrue(protectedCount > 0 && miningCount > 0, "Fixture did not exercise both categories");
        for (String name : List.of("battlesign", "javelin", "longbow", "plate_shield"))
            helper.assertTrue(TconCombatFirstIntegration.deniesBlockAttack(tool("tconstruct:" + name)),
                    "Controlled melee/ranged/shield fixture did not qualify: " + name);
        for (String name : List.of("pickaxe", "mattock", "sword", "dagger", "scythe", "melting_pan"))
            helper.assertTrue(!TconCombatFirstIntegration.deniesBlockAttack(tool("tconstruct:" + name)), name);
        helper.assertTrue(!TconCombatFirstIntegration.deniesBlockAttack(ItemStack.EMPTY), "Empty hand denied");
        helper.assertTrue(!TconCombatFirstIntegration.deniesBlockAttack(new ItemStack(Items.DIAMOND_SWORD)),
                "Non-TCon weapon denied");
        var player = FakePlayerFactory.get(helper.getLevel(), new GameProfile(UUID.randomUUID(), "weapon_input"));
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND_SWORD));
        helper.assertTrue(TconCombatFirstPolicy.deniesBlockAttack(player), "EF sword missed by shared policy");
        for (var item : List.of(Items.DIAMOND_AXE, Items.DIAMOND_PICKAXE, Items.DIAMOND_SHOVEL, Items.DIAMOND_HOE)) {
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item));
            helper.assertTrue(!TconCombatFirstPolicy.deniesBlockAttack(player), "EF tool denied: " + item);
        }
        checkMovesetRecipes(helper);
        checkStyleTeachers(helper, player);
        checkDiscoveryHit(helper, new ItemStack(Items.DIAMOND_SWORD), new ItemStack(Items.IRON_SWORD), 1, InteractionHand.OFF_HAND);
        checkDiscoveryHit(helper, tool("tconstruct:battlesign"), ItemStack.EMPTY, 0, InteractionHand.MAIN_HAND);
        helper.succeed();
    }

    private static void checkDiscoveryHit(GameTestHelper helper, ItemStack leader, ItemStack other,
                                          int index, InteractionHand hand) {
        var player = FakePlayerFactory.get(helper.getLevel(), new GameProfile(UUID.randomUUID(), "style_hit"));
        player.setItemInHand(InteractionHand.MAIN_HAND, leader);
        player.setItemInHand(InteractionHand.OFF_HAND, other);
        var patch = EpicFightCapabilities.getServerPlayerPatch(player);
        var capability = patch.getHoldingItemCapability(InteractionHand.MAIN_HAND);
        var entry = StyleCatalogue.observe(patch, leader, capability);
        var motion = capability.getAutoAttackMotion(patch).get(index);
        var victim = net.minecraft.world.entity.EntityType.HUSK.create(helper.getLevel());
        StyleDiscovery.observeAttackStart(patch);
        patch.attack(patch.getDamageSource(motion, hand), victim, hand);
        helper.assertTrue(victim.getHealth() < victim.getMaxHealth(), "No damage from " + motion.registryName());
        var hits = player.getPersistentData().getCompound(net.minecraft.world.entity.player.Player.PERSISTED_NBT_TAG)
                .getCompound("cross_mod_fixes.epicfight_moveset_hits").getCompound(entry.id());
        helper.assertTrue(hits.getBoolean(motion.registryName().toString()), "Uncredited hit: " + motion.registryName());
    }

    private static void checkMovesetRecipes(GameTestHelper helper) {
        var recipes = helper.getLevel().getRecipeManager();
        for (String recipe : List.of("enhanced_spear", "hf_murasama"))
            helper.assertTrue(recipes.byKey(ResourceLocation.parse("epicfighttinkercompat:tools/modifiers/slotless/" + recipe)).isEmpty(),
                    "Missing-addon recipe loaded: " + recipe);
        var eagleEye = ResourceLocation.parse("epicfighttinkercompat:tools/modifiers/slotless/eagle_eye_level_1");
        helper.assertTrue(recipes.byKey(eagleEye).isPresent() == ModList.get().isLoaded("p1nero_bow"),
                "Eagle Eye must follow its native mod_loaded condition");
        for (String recipe : List.of("arrow_tempest_level_1", "arrow_tempest_level_2"))
            helper.assertTrue(recipes.byKey(ResourceLocation.parse("epicfighttinkercompat:tools/modifiers/slotless/" + recipe)).isPresent(),
                    "Ordinary modifier lost: " + recipe);
        helper.assertTrue(recipes.byKey(ResourceLocation.parse("epicfighttinkercompat:wom_extractions")).isPresent(),
                "Extraction lost for previously modified weapons");
        boolean control = Boolean.getBoolean("cross_mod_fixes.nativeMovesetControl");
        for (String recipe : List.of("axe", "dagger", "greatsword", "longsword", "shortsword", "speary", "tachi", "uchigatana",
                "agony_spear", "ruine_blade", "torment_blade", "moonless", "solar", "orbit", "herrscher", "antitheus", "napoleon")) {
            var id = new ModifierId("epicfighttinkercompat", recipe);
            helper.assertTrue(ModifierManager.getValue(id).getId().equals(id), "Saved modifier no longer resolves: " + id);
            var key = ResourceLocation.parse("epicfighttinkercompat:tools/modifiers/slotless/" + recipe);
            helper.assertTrue(recipes.byKey(key).isPresent() == control, "Unexpected moveset recipe: " + key);
            helper.assertTrue(ModifierRecipeLookup.isRecipeModifier(id) == control, "Unexpected crystal recipe: " + id);
        }
    }

    private static void checkStyleTeachers(GameTestHelper helper, net.minecraft.server.level.ServerPlayer player) {
        var patch = EpicFightCapabilities.getServerPlayerPatch(player);
        helper.assertTrue(patch != null, "Missing teacher's Epic Fight patch");
        for (String teacher : List.of("minecraft:diamond_axe", "minecraft:diamond_sword", "epicfight:diamond_dagger",
                "epicfight:diamond_greatsword", "epicfight:diamond_longsword", "epicfight:diamond_spear",
                "epicfight:diamond_tachi", "epicfight:uchigatana", "wom:agony", "wom:ruine", "wom:tormented_mind",
                "wom:moonless", "wom:solar", "wom:orbit", "wom:herrscher", "wom:antitheus", "wom:napoleon")) {
            var stack = new ItemStack(ForgeRegistries.ITEMS.getValue(ResourceLocation.parse(teacher)));
            player.setItemInHand(InteractionHand.MAIN_HAND, stack);
            var capability = patch.getHoldingItemCapability(InteractionHand.MAIN_HAND);
            var entry = StyleCatalogue.observe(patch, stack, capability);
            helper.assertTrue(entry != null && entry.sources().contains(ResourceLocation.parse(teacher)),
                    "Native weapon has no discoverable combo: " + teacher);
        }

        // Simulate an already-learned style and a pre-policy tool loaded from a save.
        var learned = StyleCatalogue.observe(patch, player.getMainHandItem(),
                patch.getHoldingItemCapability(InteractionHand.MAIN_HAND));
        helper.assertTrue(!StyleState.select(player, patch, learned.id()), "Unlearned style selectable");
        StyleState.learn(player, patch, learned);
        var existing = ToolStack.copyFrom(tool("tconstruct:battlesign"));
        var axe = new ModifierId("epicfighttinkercompat", "axe");
        existing.addModifier(axe, 1);
        var saved = existing.createStack().save(new net.minecraft.nbt.CompoundTag());
        var loaded = ItemStack.of(saved.copy());
        player.setItemInHand(InteractionHand.MAIN_HAND, loaded);
        helper.assertTrue(ToolStack.from(loaded).getModifierList().stream().anyMatch(mod -> mod.getId().equals(axe)),
                "Existing axe modifier lost on load");
        // Tinkers rebuilds derived stats on load. Compare the equipped stack across style changes,
        // separately from checking that the saved modifier survived deserialization above.
        var held = patch.getHoldingItemCapability(InteractionHand.MAIN_HAND);
        var beforeSelection = loaded.save(new net.minecraft.nbt.CompoundTag()).copy();
        helper.assertTrue(StyleState.select(player, patch, learned.id()), "Cannot equip learned style on another weapon");
        var combo = StyleCombat.combo(held, patch).stream().map(motion -> motion.registryName()).toList();
        helper.assertTrue(combo.equals(learned.animations()), "Learned combo did not follow the player");
        helper.assertTrue(StyleState.select(player, patch, ""), "Cannot return to native style");
        helper.assertTrue(StyleCombat.combo(held, patch).equals(held.getAutoAttackMotion(patch)), "Native combo not restored");
        helper.assertTrue(loaded.save(new net.minecraft.nbt.CompoundTag()).equals(beforeSelection),
                "Style selection changed equipped weapon NBT: " + beforeSelection + " -> " + loaded.getTag());
    }

    @GameTest(templateNamespace = BetterContentFixes.MOD_ID, template = "empty")
    public static void reloadAndMainHandChangesAreImmediate(GameTestHelper helper) {
        var stack = tool("tconstruct:battlesign");
        helper.assertTrue(TconCombatFirstIntegration.deniesBlockAttack(stack), "Battlesign must qualify in fixture");
        var definition = ((IModifiable) stack.getItem()).getToolDefinition();
        var original = definition.getData();
        var mining = ((IModifiable) tool("tconstruct:pickaxe").getItem()).getToolDefinition().getData();
        // Exercise the real data setter used by reloads, synchronously, restoring before yielding a tick.
        try {
            definition.setData(ToolDefinitionData.EMPTY);
            helper.assertTrue(!TconCombatFirstIntegration.deniesBlockAttack(stack), "Unloaded definition denied");
            definition.setData(mining);
            helper.assertTrue(!TconCombatFirstIntegration.deniesBlockAttack(stack), "New effectiveness ignored");
            definition.setData(original);
            helper.assertTrue(TconCombatFirstIntegration.deniesBlockAttack(stack), "Reload stayed stale");
        } finally {
            definition.setData(original);
        }
        var player = FakePlayerFactory.get(helper.getLevel(), new GameProfile(UUID.randomUUID(), "tcon_swap"));
        player.setItemInHand(InteractionHand.OFF_HAND, stack);
        player.setItemInHand(InteractionHand.MAIN_HAND, tool("tconstruct:pickaxe"));
        helper.assertTrue(!TconCombatFirstPolicy.deniesBlockAttack(player), "Offhand suppressed pickaxe");
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        helper.assertTrue(TconCombatFirstPolicy.deniesBlockAttack(player), "Main-hand swap stayed stale");
        helper.succeed();
    }

    @GameTest(templateNamespace = BetterContentFixes.MOD_ID, template = "empty")
    public static void eventsAndNativeRemovalDenyEveryGameModeButAllowAbort(GameTestHelper helper) {
        var player = FakePlayerFactory.get(helper.getLevel(), new GameProfile(UUID.randomUUID(), "tcon_block"));
        var pos = helper.absolutePos(new BlockPos(2, 2, 2));
        player.setItemInHand(InteractionHand.MAIN_HAND, tool("tconstruct:battlesign"));
        for (var mode : GameType.values()) {
            player.setGameMode(mode);
            for (var action : PlayerInteractEvent.LeftClickBlock.Action.values()) {
                var event = new PlayerInteractEvent.LeftClickBlock(player, pos, Direction.UP, action);
                MinecraftForge.EVENT_BUS.post(event);
                helper.assertTrue(event.isCanceled() == (action != PlayerInteractEvent.LeftClickBlock.Action.ABORT),
                        "Wrong event handling: " + mode + "/" + action);
                if (action != PlayerInteractEvent.LeftClickBlock.Action.ABORT)
                    helper.assertTrue(event.getUseBlock() == Event.Result.DENY && event.getUseItem() == Event.Result.DENY,
                            "Block/item callbacks were not denied");
            }
            helper.getLevel().setBlock(pos, Blocks.STONE.defaultBlockState(), 3);
            var event = new BlockEvent.BreakEvent(helper.getLevel(), pos, Blocks.STONE.defaultBlockState(), player);
            MinecraftForge.EVENT_BUS.post(event);
            helper.assertTrue(event.isCanceled(), "Break backstop missing in " + mode);
            player.gameMode.destroyBlock(pos);
            helper.assertTrue(helper.getLevel().getBlockState(pos).is(Blocks.STONE), "Native removal in " + mode);
        }
        // Direct negative guard: the new listeners must not change unrelated tool events.
        player.setItemInHand(InteractionHand.MAIN_HAND, tool("tconstruct:pickaxe"));
        var normal = new PlayerInteractEvent.LeftClickBlock(player, pos, Direction.UP,
                PlayerInteractEvent.LeftClickBlock.Action.START);
        TconCombatFirstEvents.onLeftClickBlock(normal);
        helper.assertTrue(!normal.isCanceled(), "Pickaxe event changed");
        helper.succeed();
    }

    private static ItemStack tool(String id) {
        var item = ForgeRegistries.ITEMS.getValue(new ResourceLocation(id));
        if (!(item instanceof IModifiable tool)) throw new AssertionError("Missing fixture tool " + id);
        return ToolBuildHandler.buildItemRandomMaterials(tool, RandomSource.create(481));
    }
}
