package com.goodcontent.crossmodfixes.compat.tconstruct;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.OnDatapackSyncEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import slimeknights.tconstruct.library.tools.item.IModifiable;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;
import slimeknights.tconstruct.library.tools.stat.ToolStats;

public final class TconLoginToolSync {
    private TconLoginToolSync() {
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDatapackSync(final OnDatapackSyncEvent event) {
        final ServerPlayer player = event.getPlayer();
        if (player == null) return;

        final Inventory inventory = player.getInventory();
        boolean changed = rebuildAll(inventory.items);
        changed |= rebuildAll(inventory.armor);
        changed |= rebuildAll(inventory.offhand);
        if (!changed) return;

        inventory.setChanged();
        player.inventoryMenu.broadcastFullState();
    }

    private static boolean rebuildAll(final Iterable<ItemStack> stacks) {
        boolean changed = false;
        for (ItemStack stack : stacks) {
            changed |= rebuildStack(stack);
        }
        return changed;
    }

    public static boolean rebuildStack(final ItemStack stack) {
        if (stack.isEmpty() || !(stack.getItem() instanceof IModifiable)) return false;

        final var tag = stack.getTag();
        if (tag == null) return false;
        final int damage = tag.getInt(ToolStack.TAG_DAMAGE);
        final ToolStack tool = ToolStack.from(stack);
        if (tool.getMaterials().isEmpty()) return false;

        final boolean broken = tool.isBroken();
        tool.rebuildStats();
        restoreWear(tool, damage, broken);
        tool.updateStack(stack, false);
        return true;
    }

    static void restoreWear(ToolStack tool, int damage, boolean wasBroken) {
        // TCon clamps damage at the rebuilt maximum and sets the broken bit together.
        // A previously broken tool stays broken even if the new maximum has increased.
        tool.setDamage(wasBroken ? tool.getStats().getInt(ToolStats.DURABILITY) : Math.max(0, damage));
    }
}
