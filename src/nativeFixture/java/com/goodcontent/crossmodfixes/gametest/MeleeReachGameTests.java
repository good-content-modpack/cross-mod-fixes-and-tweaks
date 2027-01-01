package com.goodcontent.crossmodfixes.gametest;

import com.goodcontent.crossmodfixes.BetterContentFixes;
import com.google.gson.*;
import com.mojang.authlib.GameProfile;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraftforge.event.RegisterGameTestsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.registries.ForgeRegistries;
import slimeknights.tconstruct.library.materials.definition.MaterialId;
import slimeknights.tconstruct.library.tools.helper.ToolBuildHandler;
import slimeknights.tconstruct.library.tools.item.IModifiable;
import slimeknights.tconstruct.library.tools.nbt.MaterialNBT;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.capabilities.entitypatch.player.ServerPlayerPatch;

/** Nonshipping contact experiment. Query native server collision against a stationary line
 * of identical adult hitboxes; no HUD/model-length inference and no live player inventories. */
@Mod.EventBusSubscriber(modid = BetterContentFixes.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD)
@PrefixGameTestTemplate(false)
public final class MeleeReachGameTests {
    @SubscribeEvent public static void register(RegisterGameTestsEvent event) {
        if (Boolean.getBoolean("cross_mod_fixes.reachFixture")) event.register(MeleeReachGameTests.class);
    }
    private static final int STEPS = 32, RANGE = 10;
    @GameTest(templateNamespace = BetterContentFixes.MOD_ID, template = "empty", batch = "reach_probe")
    public static void measureGroundedRoster(GameTestHelper h) throws Exception {
        byte[] input = Files.readAllBytes(Path.of("reach-input.json"));
        var data = JsonParser.parseString(new String(input, java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
        var balance = JsonParser.parseString(Files.readString(Path.of("reach-balance.json"))).getAsJsonObject();
        var frozen = JsonParser.parseString(Files.readString(Path.of("reach-frozen.json"))).getAsJsonObject();
        var result = new JsonObject();
        result.addProperty("catalogue_sha256", HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(input)));
        h.assertTrue(frozen.get("catalogue_sha256").equals(result.get("catalogue_sha256")), "Frozen catalogue changed");
        var rows = new JsonObject(); result.add("items", rows);
        var start = h.absolutePos(new net.minecraft.core.BlockPos(1, 16, 1));
        var targets = new IdentityHashMap<Entity, Integer>();
        try {
            for (int i = 1; i <= STEPS * RANGE; i++) {
                Zombie z = new Zombie(h.getLevel()); z.setBaby(false); z.setNoAi(true); z.setNoGravity(true);
                z.moveTo(start.getX() + .5, start.getY(), start.getZ() + .5 + (double)i / STEPS, 180, 0);
                h.assertTrue(h.getLevel().addFreshEntity(z), "Failed to place reach control");
                targets.put(z, i);
            }
            for (var group : List.of("tools", "weapons")) for (var entry : data.getAsJsonArray(group)) {
                var row = entry.getAsJsonObject();
                if (row.get("model").getAsString().equals("ranged")) continue;
                String id = row.get("item").getAsString();
                try { rows.add(id, measure(h, start, targets, id, balance.getAsJsonObject(id))); }
                catch (RuntimeException | AssertionError ex) { System.out.println("REACH_REJECT " + id + " " + ex); }
            }
            var baseline = frozen.getAsJsonObject("items");
            h.assertTrue(rows.size() == 39 && rows.keySet().equals(baseline.keySet()), "Incomplete melee cohort");
            for (String id : rows.keySet()) {
                var before = baseline.getAsJsonArray(id);
                var after = rows.getAsJsonArray(id);
                h.assertTrue(before.size() == after.size(), "Strike count changed: " + id);
                for (int i = 0; i < before.size(); i++) for (String field : List.of("combo", "reach"))
                    h.assertTrue(before.get(i).getAsJsonObject().get(field).equals(after.get(i).getAsJsonObject().get(field)),
                            "Grounded contact drift: " + id + " phase " + i);
            }
            Files.writeString(Path.of("reach-observations.json"), result.toString(), StandardOpenOption.CREATE_NEW);
        } finally { targets.keySet().forEach(Entity::discard); }
        h.succeed();
    }
    private static JsonArray measure(GameTestHelper h, net.minecraft.core.BlockPos start, Map<Entity, Integer> targets, String id, JsonObject expected) {
        var item = ForgeRegistries.ITEMS.getValue(ResourceLocation.parse(id));
        if (!(item instanceof IModifiable tool)) throw new IllegalStateException("No modifiable item: " + id);
        var sample = ToolBuildHandler.buildItemRandomMaterials(tool, RandomSource.create(481));
        var parts = MaterialNBT.builder();
        for (int i = 0; i < ToolStack.from(sample).getMaterials().size(); i++) parts.add(new MaterialId("tconstruct:iron"));
        var stack = ToolBuildHandler.buildItemFromMaterials(tool, parts.build());
        var player = new ServerPlayer(h.getLevel().getServer(), h.getLevel(), new GameProfile(UUID.randomUUID(), "ReachProbe"));
        player.moveTo(start.getX() + .5, start.getY(), start.getZ() + .5, 0, 0);
        player.xo = player.getX(); player.yo = player.getY(); player.zo = player.getZ();
        player.setOnGround(true); player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        player.getAttributes().addTransientAttributeModifiers(stack.getAttributeModifiers(EquipmentSlot.MAINHAND));
        var patch = EpicFightCapabilities.getEntityPatch(player, ServerPlayerPatch.class);
        player.yBodyRot = player.yBodyRotO = player.yHeadRot = player.yHeadRotO = 0;
        patch.tick(new net.minecraftforge.event.entity.living.LivingEvent.LivingTickEvent(player));
        if (patch.getXOld() != player.getX() || patch.getYOld() != player.getY() || patch.getZOld() != player.getZ())
            throw new IllegalStateException("Native sweep not stationary");
        var cap = patch.getHoldingItemCapability(InteractionHand.MAIN_HAND);
        var nativeTool = ToolStack.from(stack);
        System.out.println("REACH_STATS " + id + " " + player.getAttributeValue(Attributes.ATTACK_SPEED)
                + " " + nativeTool.getStats().get(slimeknights.tconstruct.library.tools.stat.ToolStats.ATTACK_DAMAGE)
                + " " + player.getAttributeValue(Attributes.ATTACK_DAMAGE));
        var combo = cap.getAutoAttackMotion(patch);
        System.out.println("REACH_NATIVE " + id + " " + cap.getClass().getSimpleName() + " " + combo);
        if (combo == null || combo.size() < 3) throw new IllegalStateException("No grounded combo");
        if (Math.abs(player.getAttributeValue(Attributes.ATTACK_SPEED) - expected.get("speed").getAsDouble()) > .00001)
            throw new IllegalStateException("Attack speed drift");
        var original = stack.copy();
        var strikes = new JsonArray();
        for (int i = 0; i < combo.size() - 2; i++) {
            var attack = combo.get(i).get();
            float speed = attack.getPlaySpeed(patch, attack);
            if (!Float.isFinite(speed) || speed <= 0) throw new IllegalStateException("Invalid play speed");
            for (var phase : attack.phases) {
                if (phase.hand != InteractionHand.MAIN_HAND) continue;
                float end = Math.min(phase.contact, attack.getTotalTime());
                int max = 0;
                for (float t = phase.preDelay; t <= end;) {
                    float next = Math.min(end, (float)((Math.floor(t / (.05D * speed)) + 1) * .05D * speed));
                    if (next <= t && t < end) next = Math.min(end, t + .05f * speed);
                    for (var hit : phase.getCollidingEntities(patch, attack, t, next, speed))
                        max = Math.max(max, targets.getOrDefault(hit, 0));
                    if (next >= end || next <= t) break;
                    t = next;
                }
                if (max == 0 || max == RANGE * STEPS) throw new IllegalStateException("Unresolved contact: " + combo.get(i) + " " + phase.preDelay + ".." + end + " speed=" + speed + " max=" + max);
                var victim = (Zombie) targets.keySet().iterator().next();
                float base = (float) player.getAttributeValue(Attributes.ATTACK_DAMAGE);
                float weight = attack.getEpicFightDamageSource(patch, victim, phase).calculateDamageAgainst(player, victim, base);
                if (!(weight > 0 && Float.isFinite(weight))) throw new IllegalStateException("Invalid strike damage");
                if (Math.abs(weight - expected.get("primary").getAsFloat()) > .0001f || Math.abs(base - expected.get("base").getAsFloat()) > .0001f)
                    throw new IllegalStateException("Damage drift " + weight + " expected " + expected.get("primary") + " base " + base);
                player.setOnGround(false);
                float airborne = attack.getEpicFightDamageSource(patch, victim, phase).calculateDamageAgainst(player, victim, base);
                player.setOnGround(true);
                player.setSprinting(true);
                float sprint = attack.getEpicFightDamageSource(patch, victim, phase).calculateDamageAgainst(player, victim, base);
                player.setSprinting(false);
                if (Math.abs(airborne - base) > .0001f || Math.abs(sprint - base) > .0001f
                        || !net.minecraft.world.item.ItemStack.matches(original, stack))
                    throw new IllegalStateException("Non-grounded damage or tool changed");
                var strike = new JsonObject();
                strike.addProperty("combo", i); strike.addProperty("reach", (double)max / STEPS); strike.addProperty("damage", weight);
                strikes.add(strike);
            }
        }
        if (strikes.size() == 0) throw new IllegalStateException("No mainhand strikes");
        System.out.println("REACH_PROBE " + id + " " + strikes);
        return strikes;
    }
}
