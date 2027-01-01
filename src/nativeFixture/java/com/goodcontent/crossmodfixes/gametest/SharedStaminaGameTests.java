package com.goodcontent.crossmodfixes.gametest;

import com.goodcontent.crossmodfixes.BetterContentFixes;
import com.goodcontent.crossmodfixes.compat.stamina.SharedStamina;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.RegisterGameTestsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.capabilities.entitypatch.player.ServerPlayerPatch;

@Mod.EventBusSubscriber(modid = BetterContentFixes.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD)
@PrefixGameTestTemplate(false)
public final class SharedStaminaGameTests {
    @SubscribeEvent public static void register(RegisterGameTestsEvent event) {
        if (!ModList.get().isLoaded("parcool")) return;
        event.register(SharedStaminaGameTests.class);
    }
    @GameTest(templateNamespace = BetterContentFixes.MOD_ID, template = "empty")
    public static void movementAndCombatUseOneServerBalance(GameTestHelper h) {
        var p = new ServerPlayer(h.getLevel().getServer(), h.getLevel(), new GameProfile(UUID.randomUUID(), "StaminaProbe"));
        p.onAddedToWorld();
        try {
            var patch = EpicFightCapabilities.getEntityPatch(p, ServerPlayerPatch.class);
            var pool = SharedStamina.pool(p);
            h.assertTrue(pool != null && pool.max() > 0 && patch != null && patch.getMaxStamina() > 0, "Native pools not attached");
            float max = patch.getMaxStamina();
            pool.setValue(pool.max());
            pool.consume(pool.max() / 4);
            h.assertTrue(Math.abs(patch.getStamina() - max * .75) < .001, "Movement did not debit combat");
            patch.setStamina(max / 2);
            h.assertTrue(Math.abs(pool.value() - pool.max() / 2) < .001, "Combat did not debit movement");
            patch.setStamina(max * .75f);
            h.assertTrue(Math.abs(pool.value() - pool.max() * .75) < .001, "Explicit restore lost");
            patch.setStamina(0);
            h.assertTrue(pool.isExhausted() && !patch.hasStamina(1), "Combat did not trigger native exhaustion");
            pool.tick();
            h.assertTrue(pool.value() == 0, "Native cooldown bypassed");
        } finally { p.onRemovedFromWorld(); }
        h.succeed();
    }
}
