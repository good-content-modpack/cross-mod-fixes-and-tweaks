package com.goodcontent.crossmodfixes;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

final class MovementPresentationResourceTest {
    private static final Path MIXIN_CONFIG = Path.of("src/main/resources/cross_mod_fixes.mixins.json");
    private static final Path SOURCE_ROOT = Path.of("src/main/java/com/goodcontent/crossmodfixes");

    @Test
    void clientMixinsArePackagedOnTheClientSide() throws IOException {
        final JsonObject config = JsonParser.parseString(Files.readString(MIXIN_CONFIG)).getAsJsonObject();
        final String client = config.getAsJsonArray("client").toString();

        assertFalse(config.toString().toLowerCase(java.util.Locale.ROOT).contains("parcool"));
        assertTrue(client.contains("epicfight.EpicFightClimbCameraMixin"));
        assertFalse(client.contains("minecraft.LocalPlayerSprintMixin"));
        assertTrue(client.contains("epicfight.FirstPersonRendererMixin"));
        assertTrue(client.contains("epicfight.WearableItemLayerMixin"));
        assertFalse(client.contains("epicfightfirstperson"));
    }

    @Test
    void optionalCompatibilityIsPinnedToInspectedVersions() throws IOException {
        final String plugin = Files.readString(SOURCE_ROOT.resolve("compat/plugin/BetterContentMixinPlugin.java"));
        final String metadata = Files.readString(Path.of("src/main/resources/META-INF/mods.toml"));

        String poolGate = "hasVersion(mods, \"parcool\", \"4.0.2.0\") && hasVersion(mods, \"epicfight\", \"20.15.5\")";
        assertTrue(plugin.contains(poolGate));
        assertFalse(plugin.replace(poolGate, "").toLowerCase(java.util.Locale.ROOT).contains("parcool"));
        ModDependencyAssertions.assertOptional(metadata, "parcool", "[4.0.2.0]", "AFTER", "BOTH");
        assertTrue(plugin.contains("hasVersion(mods, \"epicfight\", \"20.15.5\")"));
        ModDependencyAssertions.assertOptional(metadata, "pingwheel", "[1.12.1,1.12.2)", "AFTER", "CLIENT");
        assertFalse(plugin.contains("epicfight_first_person_model"));
        assertFalse(metadata.contains("epicfight_first_person_model"));
    }

    @Test
    void sideAndBackDashKeepsVanillaSprintWithoutTheLegacyGestureListener() throws IOException {
        final String listener = Files.readString(SOURCE_ROOT.resolve("client/DashClient.java"));
        assertTrue(listener.contains("keys.keyLeft") && listener.contains("keys.keyDown") && listener.contains("keys.keyRight"));
        assertFalse(listener.contains("keys.keyUp"));
        assertTrue(listener.contains("GLFW.GLFW_PRESS"));
        final String config = Files.readString(SOURCE_ROOT.resolve("config/BcFixesClientConfig.java"));
        assertFalse(Files.exists(SOURCE_ROOT.resolve("mixin/parcool/DodgeMixin.java")));
        assertFalse(Files.exists(SOURCE_ROOT.resolve("client/ArrowDoubleTapDodgeClient.java")));
        assertFalse(config.contains("directionalDoubleTapDodge"));
        assertFalse(config.contains("doubleTapWindowTicks"));
        assertFalse(config.contains("replaceForwardDoubleTapSprint"));
        assertFalse(Files.exists(SOURCE_ROOT.resolve("client/ParCoolDirectionalDodgeClient.java")));
        assertFalse(Files.exists(SOURCE_ROOT.resolve("client/DirectionalDoubleTapTracker.java")));
        assertFalse(Files.exists(SOURCE_ROOT.resolve("client/VanillaDoubleTapSprintSuppressor.java")));
    }

    @Test
    void ledgeReachAndCameraHaveNoPackOverrides() {
        assertFalse(Files.exists(SOURCE_ROOT.resolve("mixin/parcool/ClingToCliffPlayerRotationMixin.java")));
        assertFalse(Files.exists(SOURCE_ROOT.resolve("mixin/parcool/ClingToCliffAscendingGrabMixin.java")));
        assertFalse(Files.exists(SOURCE_ROOT.resolve("mixin/epicfight/EpicParCoolLedgeCameraMixin.java")));
    }

    @Test
    void nativeHangOnListensToHangInput() throws Exception {
        try (var zip = ParCoolDodgeNativeContractTest.nativeJar()) {
            var method = ParCoolDodgeNativeContractTest.method(zip, "common/action/impl/HangOn", "getKeyBind");
            assertTrue(ParCoolDodgeNativeContractTest.fields(method).contains("HANG"));
        }
    }

    @Test
    void ladderVineOverrideOnlyRemovesTheNativeClimbViewLimit() throws IOException {
        final String camera = Files.readString(SOURCE_ROOT.resolve("mixin/epicfight/EpicFightClimbCameraMixin.java")).replace("\r\n", "\n");
        assertTrue(camera.contains("\"epicfight\".equals(name.getNamespace())"));
        assertTrue(camera.contains("\"biped/living/climb\".equals(name.getPath())"));
        assertTrue(camera.contains("original == null || original.viewLimit() == null"));
        assertTrue(camera.contains("original.rootTransformation(),\n                null,"));
        for (String field : new String[] {"cameraTransform", "visibilities", "rootTransformation",
                "visibilityOthers", "hasUniqueAnimation", "syncFrame"}) {
            assertTrue(camera.contains("original." + field + "()"));
        }
        assertTrue(camera.contains("require = 1") && camera.contains("allow = 1"));
        final String plugin = Files.readString(SOURCE_ROOT.resolve("compat/plugin/BetterContentMixinPlugin.java"));
        assertTrue(plugin.contains("(EPIC_FIGHT_MIXIN_PREFIX + \"EpicFightClimbCameraMixin\").equals(mixinClassName)"));
    }

    @Test
    void firstPersonPolicyHidesTheFullPlayerModelAndDoesNotTouchItemLayers() throws IOException {
        final String visibility = Files.readString(SOURCE_ROOT.resolve("client/FirstPersonLimbVisibility.java"));
        final String renderer = Files.readString(SOURCE_ROOT.resolve("mixin/epicfight/FirstPersonRendererMixin.java"));
        final String config = Files.readString(SOURCE_ROOT.resolve("config/BcFixesClientConfig.java"));
        final String armorRenderer = Files.readString(
                SOURCE_ROOT.resolve("mixin/epicfight/WearableItemLayerMixin.java"));

        assertTrue(visibility.contains("mesh.getAllParts().forEach(part -> part.setHidden(true))"));
        assertTrue(config.contains("Arms, sleeves and armor limbs stay hidden while swimming or submerged; held items remain visible."));
        assertTrue(armorRenderer.contains("firstPersonModel && BcFixesClientConfig.hideFirstPersonLimbs()"));
        assertFalse(visibility.contains("showSwimArms"));
        assertFalse(visibility.contains("isInWaterOrBubble"));
        assertFalse(visibility.contains("isSwimming"));
        assertFalse(visibility.contains("setHidden(false)"));
        assertTrue(renderer.contains("withHiddenPlayerModel(mesh, draw)"));
        // The first-person armor layer now only draws arms. Skip it before any pass or mesh mutation.
        assertTrue(armorRenderer.contains("@At(\"HEAD\"), cancellable = true, require = 1, allow = 1"));
        assertTrue(armorRenderer.contains("ci.cancel()"));
        assertFalse(armorRenderer.contains("setHidden("));
        assertTrue(visibility.contains("MeshPart::isHidden, MeshPart::setHidden"));
        assertTrue(visibility.contains("() -> hidePlayerModel(mesh), originalDraw"));
        assertFalse(armorRenderer.contains("SkinnedMesh"));
        final String scope = Files.readString(SOURCE_ROOT.resolve("client/MeshVisibilityScope.java"));
        assertTrue(scope.contains("finally"));
        assertTrue(scope.contains("hidden[i] = isHidden.test(snapshot.get(i))"));
        assertTrue(scope.contains("setHidden.accept(snapshot.get(i), hidden[i])"));
        assertTrue(renderer.contains("HumanoidMesh;draw"));
        assertTrue(renderer.contains("require = 2"));
        assertTrue(renderer.contains("hideFirstPersonPlayerLimbsBeforeDraw"));
        assertFalse(renderer.contains("prepareModel"));
        assertTrue(armorRenderer.contains("WearableItemLayer.class"));
        assertTrue(armorRenderer.contains("firstPersonModel"));
        assertTrue(armorRenderer.contains("renderLayer(Lyesman/epicfight/world/capabilities/entitypatch/LivingEntityPatch;"));
        assertTrue(armorRenderer.contains("Lnet/minecraft/client/renderer/entity/layers/HumanoidArmorLayer;"));
        assertTrue(armorRenderer.contains("hideFirstPersonArmorLimbsBeforeDraw"));
        assertTrue(!visibility.contains("PatchedItemInHandLayer"));
        assertTrue(!renderer.contains("PatchedItemInHandLayer"));
        assertTrue(!armorRenderer.contains("PatchedItemInHandLayer"));
        assertFalse(Files.exists(SOURCE_ROOT.resolve(
                "mixin/epicfightfirstperson/FirstPersonBodyRendererMixin.java")));
        assertFalse(Files.exists(SOURCE_ROOT.resolve(
                "mixin/epicfightfirstperson/FirstPersonWearableItemLayerMixin.java")));
    }
}
