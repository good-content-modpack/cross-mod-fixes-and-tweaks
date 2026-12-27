package com.goodcontent.crossmodfixes.gametest;

import com.goodcontent.crossmodfixes.BetterContentFixes;
import com.goodcontent.crossmodfixes.compat.ExtendedItemPickup;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@PrefixGameTestTemplate(false)
public final class ExtendedItemPickupGameTests {
    private ExtendedItemPickupGameTests() {
    }

    @GameTest(templateNamespace = BetterContentFixes.MOD_ID, template = "empty")
    public static void onlyLivingNonSpectatorsTouchTheExtraShell(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(2, 2, 2));
        var player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "pickup_probe")) {
            boolean spectator;
            @Override public boolean isSpectator() { return spectator; }
        };
        player.setPos(pos.getX(), pos.getY(), pos.getZ());
        var item = new ItemEntity(level, pos.getX() + 2, pos.getY(), pos.getZ(), new ItemStack(Items.STICK)) {
            int touches;
            @Override public void playerTouch(Player other) { if (other == player) touches++; }
        };
        var end = new TickEvent.PlayerTickEvent(TickEvent.Phase.END, player);
        helper.assertTrue(level.addFreshEntity(item), "Probe item must be present");
        try {
            player.spectator = true;
            ExtendedItemPickup.onPlayerTick(end);
            helper.assertTrue(item.touches == 0, "Spectators cannot pick up items");
            player.spectator = false;
            ExtendedItemPickup.onPlayerTick(end);
            helper.assertTrue(item.touches == 1, "Living player must reach the extra shell");
            player.setHealth(0);
            ExtendedItemPickup.onPlayerTick(end);
            helper.assertTrue(item.touches == 1, "Dead players cannot pick up items");
        } finally {
            item.discard();
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = BetterContentFixes.MOD_ID, template = "empty")
    public static void extraRadiusExpandsOnlyHorizontally(final GameTestHelper helper) {
        final var playerBounds = new AABB(2.2D, 2.0D, 2.2D, 2.8D, 3.8D, 2.8D);
        final var vanilla = ExtendedItemPickup.vanillaPickupBounds(playerBounds, null);
        final var extended = ExtendedItemPickup.extendHorizontally(vanilla, 1.0D);
        helper.assertTrue(extended.getYsize() == vanilla.getYsize(), "Vertical pickup reach must remain vanilla");
        helper.assertTrue(extended.getXsize() == vanilla.getXsize() + 2.0D,
                "One block must be added to both horizontal X edges");
        helper.assertTrue(extended.getZsize() == vanilla.getZsize() + 2.0D,
                "One block must be added to both horizontal Z edges");
        helper.assertTrue(!vanilla.contains(4.25D, 2.5D, 2.5D)
                        && extended.contains(4.25D, 2.5D, 2.5D),
                "The added shell must cover an ordinary item center outside vanilla reach");
        helper.succeed();
    }
}
