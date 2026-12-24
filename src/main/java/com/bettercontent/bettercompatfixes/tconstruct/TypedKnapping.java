package com.bettercontent.bettercompatfixes.tconstruct;

import com.bettercontent.bettercompatfixes.BetterContentFixes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** Narrow fork of No Tree Punching 1.20.x EventHandler (MIT; see LICENSE-NoTreePunching.txt).
 * Keep the strike and split, not NTP's global harvesting and recipe replacements. */
public final class TypedKnapping {
    private static final String MOD = BetterContentFixes.MOD_ID;
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, MOD);
    private static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, MOD);
    private static final RegistryObject<SoundEvent> STRIKE = SOUNDS.register("knapping",
        () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(MOD, "knapping")));
    private static final RegistryObject<Item> STONE = shard("stone");
    private static final RegistryObject<Item> BONE = shard("bone");
    private static final RegistryObject<Item> FLINT = shard("flint");
    private static final TagKey<Item> ROCKS = TagKey.create(Registries.ITEM, new ResourceLocation(MOD, "knappable_rocks"));
    private static final TagKey<Item> BONES = TagKey.create(Registries.ITEM, new ResourceLocation(MOD, "knappable_bones"));
    private static final TagKey<Block> BREAK_ONLY = TagKey.create(Registries.BLOCK, new ResourceLocation(MOD, "break_only_groundcover"));
    private static final TagKey<Block> SURFACES = TagKey.create(Registries.BLOCK, new ResourceLocation(MOD, "knapping_surfaces"));

    private static RegistryObject<Item> shard(String material) {
        return ITEMS.register(material + "_shard", () -> new Item(new Item.Properties()));
    }

    public static void register(IEventBus bus) {
        ITEMS.register(bus);
        SOUNDS.register(bus);
        MinecraftForge.EVENT_BUS.addListener(EventPriority.LOWEST, TypedKnapping::strike);
    }

    private static void strike(PlayerInteractEvent.RightClickBlock event) {
        // PVJ treats an empty hand as a Silk Touch pickup. Deny only that block use,
        // leaving the other hand, held items and unrelated ground cover alone.
        if (event.getItemStack().isEmpty()) {
            if (event.getLevel().getBlockState(event.getPos()).is(BREAK_ONLY)) event.setUseBlock(Event.Result.DENY);
            return;
        }
        var player = event.getEntity();
        if (player.isSpectator() || !player.mayBuild() || event.getUseItem() == Event.Result.DENY
                || event.getUseBlock() == Event.Result.DENY) return;
        var held = event.getItemStack();
        var shard = held.is(Items.FLINT) ? FLINT : held.is(ROCKS) ? STONE : held.is(BONES) ? BONE : null;
        if (shard == null) return;
        var level = event.getLevel();
        var pos = event.getPos();
        if (!level.getBlockState(pos).is(SURFACES) || !level.mayInteract(player, pos)) return;

        // Consume the interaction on both sides, including misses, before SubWild can place or throw a pebble.
        event.setCancellationResult(InteractionResult.sidedSuccess(level.isClientSide));
        event.setCanceled(true);
        if (!(player instanceof ServerPlayer)) return;
        level.playSound(null, pos, STRIKE.get(), SoundSource.BLOCKS, 1F, 1F);
        if (!level.random.nextBoolean()) return;
        var point = pos.getCenter().relative(event.getHitVec().getDirection(), 0.75);
        var drop = new ItemEntity(level, point.x, point.y, point.z, new ItemStack(shard.get(), 2));
        drop.setDefaultPickUpDelay();
        if (level.addFreshEntity(drop) && !player.getAbilities().instabuild) held.shrink(1);
    }
}
