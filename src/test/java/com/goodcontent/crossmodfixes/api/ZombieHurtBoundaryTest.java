package com.goodcontent.crossmodfixes.api;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;

import static org.junit.jupiter.api.Assertions.*;

class ZombieHurtBoundaryTest {
    @Test void fullOverrideIsTheCompiledAttributionBoundary() throws Exception {
        var zombie = read("net/minecraft/world/entity/monster/Zombie");
        var hurt = zombie.methods.stream().filter(m -> m.name.equals("hurt")
                && m.desc.equals("(Lnet/minecraft/world/damagesource/DamageSource;F)Z")).findFirst().orElseThrow();
        var calls = Arrays.stream(hurt.instructions.toArray()).filter(MethodInsnNode.class::isInstance)
                .map(MethodInsnNode.class::cast).toList();
        var damage = calls.stream().filter(call -> call.owner.equals("net/minecraft/world/entity/monster/Monster")
                && call.name.equals("hurt")).findFirst().orElseThrow();
        var reinforce = calls.stream().filter(call -> call.owner.equals("net/minecraft/server/level/ServerLevel")
                && call.name.equals("addFreshEntityWithPassengers")).findFirst().orElseThrow();
        assertTrue(calls.indexOf(damage) < calls.indexOf(reinforce));
        var wrapper = read("com/goodcontent/crossmodfixes/mixin/minecraft/CausalZombieMixin");
        assertTrue(wrapper.methods.stream().flatMap(method -> Arrays.stream(method.instructions.toArray()))
                .anyMatch(insn -> insn instanceof MethodInsnNode call && call.owner.endsWith("/CausalMobSpawns")
                        && call.name.equals("as")));
        assertTrue(Files.readString(Path.of("src/main/resources/cross_mod_fixes.mixins.json"))
                .contains("\"minecraft.CausalZombieMixin\""));
    }

    private static ClassNode read(String name) throws Exception {
        try (var input = ZombieHurtBoundaryTest.class.getResourceAsStream("/" + name + ".class")) {
            assertNotNull(input, name);
            var node = new ClassNode();
            new ClassReader(input).accept(node, 0);
            return node;
        }
    }
}
