package com.bettercontent.bettercompatfixes;

import static org.junit.jupiter.api.Assertions.*;
import com.bettercontent.bettercompatfixes.client.CombatMiningPolicy;
import com.bettercontent.bettercompatfixes.client.CombatMiningPolicy.*;
import java.nio.file.Path;
import java.util.Map;
import java.util.zip.ZipFile;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.*;
import org.objectweb.asm.commons.*;
import org.objectweb.asm.tree.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Executes the compiled routing boundary handlers and checks the pinned upstream ABI. */
public class CombatMiningBoundaryTest {
    @Test void compiledAnimationHandlerLeavesNativeToolInputUntouched() throws Exception {
        var animation = handler("CombatFirstLocalPlayerMixin", "$routeAttack");
        for (Route route : Route.values()) {
            Routing.route = route;
            var callback = new CallbackInfoReturnable<Boolean>("canPlayAttackAnimation", true, false);
            animation.getMethod("run", CallbackInfoReturnable.class).invoke(animation.getConstructor().newInstance(), callback);
            assertEquals(route != Route.NATIVE, callback.isCancelled());
            if (route != Route.NATIVE) assertEquals(route == Route.COMBAT, callback.getReturnValue());
        }
    }

    @Test void onlyCombatFirstItemsOverrideNativeInput() {
        for (ItemKind kind : ItemKind.values()) for (Target target : Target.values()) {
            assertEquals(Route.NATIVE, CombatMiningPolicy.decide(false, true, kind, target));
            assertEquals(Route.NATIVE, CombatMiningPolicy.decide(true, false, kind, target));
            var expected = kind == ItemKind.OTHER || target == Target.NONLIVING ? Route.NATIVE : Route.COMBAT;
            assertEquals(expected, CombatMiningPolicy.decide(true, true, kind, target));
        }
    }

    @Test void upstreamAndProductionTargetsArePinnedAndClientOnly() throws Exception {
        var nativeJar = Path.of(System.getProperty("user.home"), ".cache/bc/packwiz-downloads/mods/epic-fight-20.14.17-mc1.20.1-forge.jar");
        try (var z = new ZipFile(nativeJar.toFile())) {
            var local = read(z, "yesman/epicfight/client/world/capabilites/entitypatch/player/LocalPlayerPatch.class");
            assertEquals(1, local.methods.stream().filter(m -> m.name.equals("canPlayAttackAnimation") && m.desc.equals("()Z")).count());
            var events = read(z, "yesman/epicfight/client/events/engine/ControlEngine$Events.class");
            var method = events.methods.stream().filter(m -> m.name.equals("interactionEvent")).findFirst().orElseThrow();
            boolean foundPreference = false, foundContains = false;
            for (var n : method.instructions) {
                if (n instanceof FieldInsnNode f && f.name.equals("combatPreferredItems")) foundPreference = true;
                if (n instanceof MethodInsnNode call && call.owner.equals("java/util/Set") && call.name.equals("contains")) {
                    assertTrue(foundPreference, "Ordinal zero must still belong to combatPreferredItems"); foundContains = true; break;
                }
            }
            assertTrue(foundContains);
        }
        try (var z = new ZipFile(Path.of("build/libs/better-compat-fixes-0.1.9.jar").toFile())) {
            var adapter = read(z, "com/bettercontent/bettercompatfixes/client/CombatMiningRouting.class");
            var current = adapter.methods.stream().filter(m -> m.name.equals("current")).findFirst().orElseThrow();
            boolean usesSharedPolicy = false;
            for (var n : current.instructions) if (n instanceof MethodInsnNode call) {
                assertNotEquals("getMainHandItem", call.name, "Production MC calls must be reobfuscated");
                assertNotEquals("canAttackBlock", call.name);
                assertNotEquals("m_6777_", call.name, "Do not override native tool permissions");
                if (call.owner.endsWith("/TconCombatFirstPolicy") && call.name.equals("deniesBlockAttack")) usesSharedPolicy = true;
            }
            assertTrue(usesSharedPolicy);
            var facade = read(z, "com/bettercontent/bettercompatfixes/compat/TconCombatFirstPolicy.class");
            assertTrue(facade.methods.stream().flatMap(m -> java.util.Arrays.stream(m.instructions.toArray()))
                    .anyMatch(n -> n instanceof MethodInsnNode call && call.name.equals("m_21205_")),
                    "The shared policy must read the reobfuscated main hand");
            String config = new String(z.getInputStream(z.getEntry("better_compat_fixes.tcon_combat_first.mixins.json")).readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
            assertTrue(config.contains("\"client\"")); assertFalse(config.contains("\"mixins\""));
            assertFalse(config.contains("CombatMiningInteractionMixin"));
            assertNull(z.getEntry("com/bettercontent/bettercompatfixes/mixin/tconcombat/CombatMiningInteractionMixin.class"));
            for (String name : new String[]{"CombatFirstLocalPlayerMixin", "CombatFirstMinecraftMixin"})
                assertNotNull(z.getEntry("com/bettercontent/bettercompatfixes/mixin/tconcombat/" + name + ".class"));
        }
    }
    private static ClassNode read(ZipFile z, String path) throws Exception {
        var node = new ClassNode(); new ClassReader(z.getInputStream(z.getEntry(path))).accept(node, 0); return node;
    }
    private static Class<?> handler(String name, String suffix) throws Exception {
        var source = new ClassNode();
        try (var input = CombatMiningBoundaryTest.class.getClassLoader().getResourceAsStream(
                "com/bettercontent/bettercompatfixes/mixin/tconcombat/" + name + ".class")) {
            assertNotNull(input); new ClassReader(input).accept(source, 0);
        }
        var method = source.methods.stream().filter(m -> m.name.endsWith(suffix)).findFirst().orElseThrow();
        method.name = "run"; method.access = Opcodes.ACC_PUBLIC | (method.access & Opcodes.ACC_STATIC);
        var output = new ClassNode(); output.version = Opcodes.V17; output.access = Opcodes.ACC_PUBLIC;
        output.name = "com/bettercontent/bettercompatfixes/Isolated" + name; output.superName = "java/lang/Object";
        output.methods.add(method);
        var ctor = new MethodNode(Opcodes.ACC_PUBLIC, "<init>", "()V", null, null);
        ctor.instructions.add(new VarInsnNode(Opcodes.ALOAD, 0));
        ctor.instructions.add(new MethodInsnNode(Opcodes.INVOKESPECIAL, "java/lang/Object", "<init>", "()V", false));
        ctor.instructions.add(new InsnNode(Opcodes.RETURN)); output.methods.add(ctor);
        var writer = new ClassWriter(ClassWriter.COMPUTE_FRAMES);
        output.accept(new ClassRemapper(writer, new Remapper() {
            @Override public String map(String type) {
                return type.equals("com/bettercontent/bettercompatfixes/client/CombatMiningRouting") ? Type.getInternalName(Routing.class) : type;
            }
        }));
        var bytes = writer.toByteArray();
        return new ClassLoader(CombatMiningBoundaryTest.class.getClassLoader()) { Class<?> emit() { return defineClass(null, bytes, 0, bytes.length); } }.emit();
    }
    public static class Routing { public static Route route; public static Route current() { return route; } }
}
