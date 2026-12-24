package com.bettercontent.bettercompatfixes.gametest;

import com.bettercontent.bettercompatfixes.BetterContentFixes;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.registries.ForgeRegistries;

@PrefixGameTestTemplate(false)
public final class TypedKnappingGameTests {
    @GameTest(templateNamespace = BetterContentFixes.MOD_ID, template = "empty")
    public static void splitOnlyOnStoneAndKeepMaterial(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(1, 1, 1));
        var player = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "knapper"));
        player.getAbilities().instabuild = false;
        var hit = new BlockHitResult(pos.getCenter().relative(Direction.UP, 0.5), Direction.UP, pos, false);
        var hand = InteractionHand.MAIN_HAND;
        for (var input : new String[]{"minecraft:flint", "minecraft:bone", "subwild:pebble",
                "subwild:sandstone_pebble", "subwild:red_sandstone_pebble"}) {
            if (input.startsWith("subwild:") && !net.minecraftforge.fml.ModList.get().isLoaded("subwild")) continue;
            var item = ForgeRegistries.ITEMS.getValue(new ResourceLocation(input));
            helper.assertTrue(item != null && item != Items.AIR, "Missing knapping input: " + input);
            var stack = new ItemStack(item, 2);
            player.setItemInHand(hand, stack);
            level.setBlockAndUpdate(pos, Blocks.DIRT.defaultBlockState());
            helper.assertFalse(MinecraftForge.EVENT_BUS.post(new PlayerInteractEvent.RightClickBlock(player, hand, pos, hit)), "Intercepted dirt");
            helper.assertTrue(stack.getCount() == 2, "Invalid surface consumed input: " + input);
            var material = input.startsWith("minecraft:") ? input.substring(10) : "stone";
            var shard = ForgeRegistries.ITEMS.getValue(new ResourceLocation(BetterContentFixes.MOD_ID, material + "_shard"));
            for (var surface : new Block[]{Blocks.COBBLESTONE, Blocks.STONE}) {
                level.setBlockAndUpdate(pos, surface.defaultBlockState());
                int before = stack.getCount();
                helper.assertTrue(MinecraftForge.EVENT_BUS.post(new PlayerInteractEvent.RightClickBlock(player, hand, pos, hit)), "Strike fell through to placement");
                helper.assertTrue(stack.getCount() == before - 1, "Expected one input consumed: " + input);
                var drops = level.getEntitiesOfClass(ItemEntity.class, new AABB(pos.above()));
                helper.assertTrue(drops.size() == 1 && drops.get(0).getItem().is(shard) && drops.get(0).getItem().getCount() == 1, "Expected one matching shard per strike: " + input);
                drops.get(0).discard();
            }
        }
        if (net.minecraftforge.fml.ModList.get().isLoaded("projectvibrantjourneys")) {
            for (var cover : new String[]{"rocks", "mossy_rocks", "sandstone_rocks", "red_sandstone_rocks",
                    "bones", "charred_bones", "muddy_bones", "twigs", "seashells"}) {
                var id = new ResourceLocation("projectvibrantjourneys", cover);
                var decoration = ForgeRegistries.BLOCKS.getValue(id);
                helper.assertTrue(decoration != null && decoration != Blocks.AIR, "Missing ground cover: " + id);
                level.setBlockAndUpdate(pos, Blocks.COBBLESTONE.defaultBlockState());
                player.setItemInHand(hand, new ItemStack(decoration));
                helper.assertFalse(MinecraftForge.EVENT_BUS.post(new PlayerInteractEvent.RightClickBlock(player, hand, pos, hit)), "Decoration knapped: " + id);
                level.setBlockAndUpdate(pos.below(), Blocks.DIRT.defaultBlockState());
                var state = decoration.defaultBlockState();
                level.setBlockAndUpdate(pos, state);
                boolean harvest = !cover.equals("seashells");
                for (var side : InteractionHand.values()) {
                    player.setItemInHand(side, ItemStack.EMPTY);
                    var event = new PlayerInteractEvent.RightClickBlock(player, side, pos, hit);
                    MinecraftForge.EVENT_BUS.post(event);
                    helper.assertTrue((event.getUseBlock() == net.minecraftforge.eventbus.api.Event.Result.DENY) == harvest,
                            "Wrong empty-hand interaction: " + id);
                }
                if (!harvest) continue;
                var silk = new ItemStack(Items.IRON_PICKAXE);
                silk.enchant(Enchantments.SILK_TOUCH, 1);
                for (int i = 0; i < 16; i++) {
                    var recovered = Block.getDrops(state, level, pos, null, player, silk);
                    helper.assertTrue(recovered.size() == 1 && recovered.get(0).is(decoration.asItem())
                            && recovered.get(0).getCount() == 1, "Silk Touch must only return the decoration: " + id);
                    var loose = Block.getDrops(state, level, pos, null, player, ItemStack.EMPTY);
                    helper.assertTrue(!loose.isEmpty() && loose.size() <= 2 && loose.stream().noneMatch(s -> s.is(decoration.asItem())),
                            "Empty or repeatable harvest: " + id);
                }
            }
        }
        helper.succeed();
    }
}
