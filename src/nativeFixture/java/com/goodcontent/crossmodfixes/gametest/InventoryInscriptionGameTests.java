package com.goodcontent.crossmodfixes.gametest;

import com.goodcontent.crossmodfixes.BetterContentFixes;
import com.hollingsworth.arsnouveau.api.registry.GlyphRegistry;
import com.hollingsworth.arsnouveau.api.spell.AbstractSpellPart;
import com.hollingsworth.arsnouveau.api.spell.Spell;
import com.hollingsworth.arsnouveau.api.spell.SpellCaster;
import com.hollingsworth.arsnouveau.api.spell.SpellStats;
import com.hollingsworth.arsnouveau.api.util.ManaUtil;
import com.hollingsworth.arsnouveau.common.capability.ANPlayerDataCap;
import com.hollingsworth.arsnouveau.common.spell.augment.AugmentAccelerate;
import com.hollingsworth.arsnouveau.common.spell.effect.EffectBreak;
import com.hollingsworth.arsnouveau.common.spell.effect.EffectLeap;
import com.hollingsworth.arsnouveau.common.spell.effect.EffectLight;
import com.hollingsworth.arsnouveau.common.spell.effect.EffectPickup;
import com.hollingsworth.arsnouveau.common.spell.method.MethodProjectile;
import com.hollingsworth.arsnouveau.common.spell.method.MethodSelf;
import com.hollingsworth.arsnouveau.common.spell.method.MethodTouch;
import com.hollingsworth.arsnouveau.setup.registry.CapabilityRegistry;
import com.hollingsworth.arsnouveau.setup.registry.ItemsRegistry;
import com.mojang.authlib.GameProfile;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.TagParser;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.RegisterGameTestsEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@Mod.EventBusSubscriber(modid = BetterContentFixes.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class InventoryInscriptionGameTests {
    @SubscribeEvent public static void register(RegisterGameTestsEvent event) {
        if (ModList.get().isLoaded("ars_nouveau")) event.register(ArsCases.class);
    }

    @PrefixGameTestTemplate(false)
    public static final class ArsCases {
        private static ItemStack parchment(AbstractSpellPart... parts) {
            var sheet = new ItemStack(ItemsRegistry.SPELL_PARCHMENT);
            new SpellCaster(sheet).setSpell(new Spell(parts));
            return sheet;
        }

        private static ItemStack preview(InventoryMenu menu, ItemStack a, ItemStack b) {
            menu.getSlot(1).set(a);
            menu.getSlot(4).set(b);
            return menu.getSlot(0).getItem();
        }

        @GameTest(templateNamespace = BetterContentFixes.MOD_ID, template = "empty")
        public static void inscribeAndMine(GameTestHelper h) throws Exception {
            var level = h.getLevel();
            var miner = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "GridMiner"));
            var other = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "GridArcher"));
            var starting = GlyphRegistry.getDefaultStartingSpells();
            h.assertTrue(!starting.contains(MethodTouch.INSTANCE) && !starting.contains(EffectBreak.INSTANCE)
                    && CapabilityRegistry.getPlayerDataCap(miner).orElseThrow(IllegalStateException::new).getKnownGlyphs().isEmpty(),
                    "Excavation test requires an untrained miner, not upstream starter glyphs");
            var grid = miner.inventoryMenu;
            var wand = new ItemStack(ItemsRegistry.WAND);
            wand.setHoverName(Component.literal("My wand"));
            wand.getOrCreateTag().putInt("customData", 42);
            var blank = wand.copy();
            // Match the serialized field loot rather than round-tripping through the same encoder.
            var sheet = new ItemStack(ItemsRegistry.SPELL_PARCHMENT);
            sheet.setTag(TagParser.parseTag("""
                    {"ars_nouveau:caster":{current_slot:0,spell_count:1,spells:{spell0:{name:"Excavation",
                    recipe:{size:2,part0:"ars_nouveau:glyph_touch",part1:"ars_nouveau:glyph_break"},
                    spellColor:{type:"ars_nouveau:constant",r:180,g:75,b:255},
                    sound:{soundTag:{id:"ars_nouveau:fire_family"},volume:1,pitch:1}}}}}
                    """));
            sheet.setCount(2);
            var original = sheet.copy();
            var result = preview(grid, sheet, wand);
            h.assertTrue(result.is(ItemsRegistry.WAND.asItem()), "Missing inventory Touch wand");
            h.assertTrue(ItemStack.matches(wand, blank) && ItemStack.matches(sheet, original), "Preview edited inputs");
            h.assertTrue(result.getHoverName().getString().equals("My wand") && result.getTag().getInt("customData") == 42,
                    "Lost tool metadata");

            var shot = parchment(MethodProjectile.INSTANCE, EffectLight.INSTANCE);
            var expectedArrow = List.of(MethodProjectile.INSTANCE, EffectLight.INSTANCE);
            var bow = new ItemStack(ItemsRegistry.SPELL_BOW);
            bow.setDamageValue(13);
            var arrow = preview(other.inventoryMenu, bow, shot);
            h.assertTrue(arrow.is(ItemsRegistry.SPELL_BOW.asItem()) && arrow.getDamageValue() == 13
                    && new SpellCaster(arrow).getSpell().recipe.equals(expectedArrow),
                    "Bow form or wear changed");
            grid.clicked(0, 0, ClickType.PICKUP, miner);
            original.setCount(1);
            h.assertTrue(ItemStack.matches(grid.getSlot(1).getItem(), original), "Expected one intact parchment left");
            h.assertTrue(grid.getSlot(4).getItem().isEmpty(), "Wand not consumed: " + grid.getSlot(4).getItem());
            // The remaining sheet alone now matches Ars's wipe_spell_parchment recipe.
            h.assertTrue(grid.getSlot(0).getItem().is(ItemsRegistry.BLANK_PARCHMENT.asItem()), "Stale inscription result");
            h.assertTrue(ItemStack.matches(other.inventoryMenu.getSlot(0).getItem(), arrow)
                    && new SpellCaster(arrow).getSpell().recipe.equals(expectedArrow), "Shared result");
            other.inventoryMenu.clicked(0, 0, ClickType.QUICK_MOVE, other);
            h.assertTrue(other.inventoryMenu.getSlot(1).getItem().isEmpty() && other.inventoryMenu.getSlot(4).getItem().isEmpty()
                    && other.getInventory().countItem(ItemsRegistry.SPELL_BOW.asItem()) == 1, "Shift crafting failed");
            var saved = ItemStack.of(grid.getCarried().save(new CompoundTag()));
            grid.setCarried(ItemStack.EMPTY);
            var spell = new SpellCaster(saved).getSpell();
            h.assertTrue(spell.recipe.equals(List.of(MethodTouch.INSTANCE, EffectBreak.INSTANCE))
                    && spell.name.equals("Excavation"), "Touch or spell name lost on reload");
            h.assertTrue(preview(grid, saved.copy(), shot).isEmpty(), "Rewrote a nonblank tool");
            h.assertTrue(preview(grid, blank, parchment(MethodSelf.INSTANCE, EffectLeap.INSTANCE)).isEmpty(), "Self wand");
            h.assertTrue(preview(grid, blank, new ItemStack(ItemsRegistry.SPELL_PARCHMENT)).isEmpty(), "Empty parchment");
            h.assertTrue(preview(grid, blank, parchment(MethodTouch.INSTANCE)).isEmpty(), "Form without effect");
            var corrupt = original.copy();
            var recipe = corrupt.getTagElement("ars_nouveau:caster").getCompound("spells").getCompound("spell0").getCompound("recipe");
            recipe.putString("part1", "unknown:missing");
            h.assertTrue(preview(grid, blank, corrupt).isEmpty(), "Unknown glyph");
            recipe.putInt("size", Integer.MAX_VALUE);
            h.assertTrue(preview(grid, blank, corrupt).isEmpty(), "Oversized spell");
            grid.getSlot(2).set(new ItemStack(Items.DIRT));
            h.assertTrue(preview(grid, blank, shot).isEmpty(), "Consumed unrelated ingredient");
            grid.getSlot(2).set(ItemStack.EMPTY);
            var projectile = preview(grid, blank, parchment(EffectLight.INSTANCE));
            h.assertTrue(new SpellCaster(projectile).getSpell().recipe.equals(List.of(MethodProjectile.INSTANCE,
                    AugmentAccelerate.INSTANCE, EffectLight.INSTANCE)), "Form-free wand lost its native prefix");
            var leap = parchment(MethodSelf.INSTANCE, EffectLeap.INSTANCE);
            var mirror = preview(grid, leap, new ItemStack(ItemsRegistry.ENCHANTERS_MIRROR));
            h.assertTrue(new SpellCaster(mirror).getSpell().recipe.equals(List.of(MethodSelf.INSTANCE, EffectLeap.INSTANCE)),
                    "Duplicated Self");
            var horn = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("ars_elemental", "spell_horn"));
            var area = preview(grid, leap, new ItemStack(horn));
            h.assertTrue(!area.isEmpty() && new SpellCaster(area).getSpell().recipe.equals(List.of(EffectLeap.INSTANCE)),
                    "Horn must store effects without Self");

            var prospector = preview(grid, blank, parchment(MethodTouch.INSTANCE, EffectBreak.INSTANCE, EffectPickup.INSTANCE));
            h.assertTrue(!prospector.isEmpty() && new SpellCaster(prospector).getSpell().recipe.equals(
                    List.of(MethodTouch.INSTANCE, EffectBreak.INSTANCE, EffectPickup.INSTANCE)), "Lost Touch or Pickup");
            checkMining(h, miner, saved);
            checkLearning(h, miner, other);
            checkLight(h, miner, other);
            h.succeed();
        }

        private static void checkMining(GameTestHelper h, FakePlayer miner, ItemStack saved) {
            var level = h.getLevel();
            var spell = new SpellCaster(saved).getSpell();
            var pos = h.absolutePos(new BlockPos(1, 1, 1));
            level.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
            miner.moveTo(pos.getX() + .5, pos.getY() + 1, pos.getZ() + .5, 0, 90);
            miner.setItemInHand(InteractionHand.MAIN_HAND, saved);
            var mana = CapabilityRegistry.getMana(miner).orElseThrow(IllegalStateException::new);
            h.assertTrue(mana.getBookTier() == 0 && mana.getGlyphBonus() == 0 && ManaUtil.getMaxMana(miner) == 100
                    && ManaUtil.getManaRegen(miner) == 5 && spell.getCost() == 15, "Unexpected pre-book mining budget");
            mana.setMaxMana(ManaUtil.getMaxMana(miner));
            mana.setMana(mana.getMaxMana());
            saved.use(level, miner, InteractionHand.MAIN_HAND);
            h.assertTrue(level.getBlockState(pos).isAir(), "Touch wand did not mine the block");
            h.assertTrue(level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(.5)).stream()
                    .anyMatch(drop -> drop.getItem().is(Items.COBBLESTONE)), "Missing stone drop");
            h.assertTrue(mana.getCurrentMana() == 100 - spell.getCost() && spell.getCost() > 0, "Wrong mana charge");

            for (var rock : List.of(Blocks.ANDESITE, Blocks.GRANITE)) {
                level.setBlockAndUpdate(pos, rock.defaultBlockState());
                saved.use(level, miner, InteractionHand.MAIN_HAND);
                h.assertTrue(level.getBlockState(pos).isAir() && level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(.5))
                        .stream().anyMatch(drop -> drop.getItem().is(rock.asItem())), "Missing harvest: " + rock);
            }
            h.assertTrue(mana.getCurrentMana() == 55, "Three casts must each spend 15 mana without a refill");
            level.setBlockAndUpdate(pos, Blocks.COAL_ORE.defaultBlockState());
            var vetoed = new AtomicBoolean();
            Consumer<BlockEvent.BreakEvent> protection = event -> {
                if (event.getPlayer() == miner && pos.equals(event.getPos())) {
                    event.setCanceled(true);
                    vetoed.set(true);
                }
            };
            MinecraftForge.EVENT_BUS.addListener(protection);
            try {
                saved.use(level, miner, InteractionHand.MAIN_HAND);
                h.assertTrue(vetoed.get() && level.getBlockState(pos).is(Blocks.COAL_ORE), "Bypassed break protection");
            } finally {
                MinecraftForge.EVENT_BUS.unregister(protection);
            }
            saved.use(level, miner, InteractionHand.MAIN_HAND);
            h.assertTrue(level.getBlockState(pos).isAir() && level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(.5))
                    .stream().anyMatch(drop -> drop.getItem().is(Items.COAL)), "Missing unprotected ore drop");
        }

        private static void checkLearning(GameTestHelper h, FakePlayer miner, FakePlayer other) {
            var knowledge = CapabilityRegistry.getPlayerDataCap(miner).orElseThrow(IllegalStateException::new);
            h.assertTrue(knowledge.getKnownGlyphs().isEmpty(), "Inscribing or casting taught the miner a glyph");
            var glyph = BuiltInRegistries.ITEM.get(EffectBreak.INSTANCE.getRegistryName());
            var first = new ItemStack(glyph);
            miner.setItemInHand(InteractionHand.MAIN_HAND, first);
            first.use(h.getLevel(), miner, InteractionHand.MAIN_HAND);
            h.assertTrue(first.isEmpty() && knowledge.knowsGlyph(EffectBreak.INSTANCE), "Learning did not consume the glyph");
            var restored = new ANPlayerDataCap();
            restored.deserializeNBT(knowledge.serializeNBT());
            h.assertTrue(restored.knowsGlyph(EffectBreak.INSTANCE), "Knowledge lost after save/load");
            var spare = new ItemStack(glyph);
            miner.setItemInHand(InteractionHand.MAIN_HAND, spare);
            spare.use(h.getLevel(), miner, InteractionHand.MAIN_HAND);
            h.assertTrue(spare.getCount() == 1 && knowledge.getKnownGlyphs().size() == 1, "Duplicate glyph wasted");
            miner.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            other.setItemInHand(InteractionHand.MAIN_HAND, spare);
            spare.use(h.getLevel(), other, InteractionHand.MAIN_HAND);
            h.assertTrue(spare.isEmpty() && CapabilityRegistry.getPlayerDataCap(other).orElseThrow(IllegalStateException::new)
                    .knowsGlyph(EffectBreak.INSTANCE), "Traded glyph did not teach the other player");
        }

        private static void checkLight(GameTestHelper h, FakePlayer miner, FakePlayer other) {
            var stats = new SpellStats.Builder().build();
            EffectLight.INSTANCE.onResolveEntity(new EntityHitResult(miner), h.getLevel(), miner, stats, null, null);
            EffectLight.INSTANCE.onResolveEntity(new EntityHitResult(other), h.getLevel(), miner, stats, null, null);
            h.assertTrue(!miner.hasEffect(MobEffects.NIGHT_VISION) && !other.hasEffect(MobEffects.NIGHT_VISION)
                    && other.hasEffect(MobEffects.GLOWING), "Light should reveal targets without granting Night Vision");
        }
    }
}
