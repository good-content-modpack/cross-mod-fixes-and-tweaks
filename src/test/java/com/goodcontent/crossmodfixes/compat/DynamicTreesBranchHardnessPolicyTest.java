package com.goodcontent.crossmodfixes.compat;

import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DynamicTreesBranchHardnessPolicyTest {
    @Test
    void inheritsEachSpeciesNativeLogHardnessAndPreservesUnbreakableLogs() {
        assertEquals(0.5F, DynamicTreesBranchHardnessPolicy.resolve(0.5F));
        assertEquals(1.5F, DynamicTreesBranchHardnessPolicy.resolve(1.5F));
        assertEquals(5.0F, DynamicTreesBranchHardnessPolicy.resolve(5.0F));
        assertEquals(-1.0F, DynamicTreesBranchHardnessPolicy.resolve(-1.0F));
    }

    @Test
    void missingOrNonFiniteNativeHardnessUsesPinnedDynamicTreesFallback() {
        assertEquals(2.0F, DynamicTreesBranchHardnessPolicy.resolve(null));
        assertEquals(2.0F, DynamicTreesBranchHardnessPolicy.resolve(Float.NaN));
        assertEquals(2.0F, DynamicTreesBranchHardnessPolicy.resolve(Float.POSITIVE_INFINITY));
    }

    private static ClassNode branchClass(String name) throws Exception {
        String path = "/com/ferreusveritas/dynamictrees/block/branch/" + name + ".class";
        try (var stream = DynamicTreesBranchHardnessPolicyTest.class.getResourceAsStream(path)) {
            var node = new ClassNode();
            new ClassReader(stream).accept(node, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
            return node;
        }
    }

    @Test
    void targetsTheRadiusScalingOverrideInheritedByThickTrunks() throws Exception {
        var basic = branchClass("BasicBranchBlock");
        var thick = branchClass("ThickBranchBlock");
        var hardness = basic.methods.stream().filter(m -> m.name.equals("getHardness")).findFirst().orElseThrow();
        assertTrue(java.util.Arrays.stream(hardness.instructions.toArray()).anyMatch(instruction ->
                instruction instanceof FieldInsnNode field && field.name.equals("TREE_HARDNESS_MULTIPLIER")));
        assertEquals(basic.name, thick.superName);
        assertTrue(thick.methods.stream().noneMatch(m -> m.name.equals(hardness.name) && m.desc.equals(hardness.desc)));
    }

    @Test
    void pinnedDynamicTreesBranchMixinUsesFamilyPrimitiveLogAndIsRegistered() throws Exception {
        Path root = Path.of(".");
        String mixin = Files.readString(root.resolve(
                "src/main/java/com/goodcontent/crossmodfixes/mixin/dynamictrees/BranchHardnessMixin.java"));
        String config = Files.readString(root.resolve("src/main/resources/cross_mod_fixes.mixins.json"));
        String plugin = Files.readString(root.resolve(
                "src/main/java/com/goodcontent/crossmodfixes/compat/plugin/BetterContentMixinPlugin.java"));
        String commonConfig = Files.readString(root.resolve(
                "src/main/java/com/goodcontent/crossmodfixes/config/BcFixesConfig.java"));
        String pinnedMod = Files.readString(root.resolve("../../good-content-modpack/mods/dynamictrees.pw.toml"));

        assertTrue(mixin.contains("@Mixin(value = BasicBranchBlock.class"));
        assertTrue(mixin.contains("@Inject(method = \"getHardness\""));
        assertTrue(mixin.contains("!DynamicTreesHardnessSync.enabled(level)"));
        String sync = Files.readString(root.resolve(
                "src/main/java/com/goodcontent/crossmodfixes/compat/DynamicTreesHardnessSync.java"));
        assertTrue(sync.contains("? Boolean.TRUE.equals(received)"));
        assertTrue(sync.contains(": BcFixesConfig.dynamicTreesSpeciesHardness()"));
        assertTrue(sync.contains("NetworkDirection.PLAY_TO_CLIENT"));
        assertTrue(sync.contains("PlayerEvent.PlayerLoggedInEvent"));
        assertTrue(sync.contains("ModConfigEvent.Reloading"));
        assertTrue(mixin.contains("getFamily(state, level, pos)"));
        assertTrue(mixin.contains("getPrimitiveLog()"));
        assertTrue(mixin.contains("getDestroySpeed(level, pos)"));
        assertTrue(config.contains("\"dynamictrees.BranchHardnessMixin\""));
        assertTrue(plugin.contains("if (DYNAMIC_TREES_BRANCH_HARDNESS_MIXIN.equals(mixinClassName))"));
        assertTrue(plugin.contains("return hasVersion(mods, \"dynamictrees\", \"1.20.1-1.4.11\")"));
        assertTrue(commonConfig.contains(".define(\"speciesHardness\", true)"));
        assertTrue(pinnedMod.contains("filename = \"DynamicTrees-1.20.1-1.4.11.jar\""));
        assertTrue(pinnedMod.contains("hash = \"54b922ba139e914484b47ddfb21d83ab91c5f376\""));
    }
}
