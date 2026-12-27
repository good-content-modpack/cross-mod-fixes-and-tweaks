package com.goodcontent.crossmodfixes.client;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.zip.ZipFile;
import javax.imageio.ImageIO;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;

import static org.junit.jupiter.api.Assertions.*;

class FirstPersonToolPoseTest {
    @Test
    void rendererLeavesEpicFightJointMatricesUntouched() throws Exception {
        var renderer = new ClassNode();
        try (var bytes = getClass().getResourceAsStream(
                "/com/goodcontent/crossmodfixes/mixin/epicfight/FirstPersonRendererMixin.class")) {
            assertNotNull(bytes);
            new ClassReader(bytes).accept(renderer, 0);
        }
        for (var method : renderer.methods) {
            assertFalse(method.desc.endsWith("OpenMatrix4f;"), method.name);
            for (var instruction : method.instructions) {
                // The draw wrapper forwards the entire array, never reads individual joints.
                assertNotEquals(Opcodes.AALOAD, instruction.getOpcode(), method.name);
                if (instruction instanceof MethodInsnNode call) {
                    assertFalse(call.owner.endsWith("/OpenMatrix4f"), method.name);
                    assertFalse(call.desc.contains("[Lyesman/epicfight/api/utils/math/OpenMatrix4f;")
                            && !call.name.startsWith("lambda$") && !call.name.equals("call"), method.name);
                }
            }
        }
    }

    @Test
    void nativeIdleKeepsToolHeadsBelowViewAtBothEndsOfTheBreath() throws Exception {
        try (var epic = new ZipFile(System.getProperty("bc.markerRender.10509594"));
             var tcon = new ZipFile(System.getProperty("bc.tcon.native"))) {
            for (int frame : List.of(0, 1)) {
                var hand = handAt(epic, "idle", frame);
                for (String tool : List.of("pickaxe", "hand_axe")) {
                    var head = ImageIO.read(tcon.getInputStream(tcon.getEntry(
                            "assets/tconstruct/textures/item/tool/" + tool + "/head_tconstruct_iron.png")));
                    assertEquals(0, visiblePixels(head, hand), tool + " frame " + frame);
                }
            }
        }
    }

    private static Matrix4f handAt(ZipFile epic, String name, int frame) throws Exception {
        var clip = epic.getEntry("assets/epicfight/animmodels/animations/biped/living/" + name + ".json");
        var animation = JsonParser.parseReader(new InputStreamReader(epic.getInputStream(clip),
                StandardCharsets.UTF_8)).getAsJsonObject().getAsJsonArray("animation");
        // Blender-to-Minecraft correction followed by the native right-hand joint chain.
        var hand = new Matrix4f().rotateX((float) -Math.PI / 2);
        for (String bone : List.of("Root", "Torso", "Chest", "Shoulder_R", "Arm_R", "Hand_R", "Tool_R")) {
            JsonObject joint = animation.asList().stream().map(e -> e.getAsJsonObject())
                    .filter(j -> bone.equals(j.get("name").getAsString())).findFirst().orElseThrow();
            var values = joint.getAsJsonArray("transform").get(frame).getAsJsonArray();
            float[] matrix = new float[16];
            for (int i = 0; i < matrix.length; i++) matrix[i] = values.get(i).getAsFloat();
            hand.mul(new Matrix4f().set(matrix).transpose());
        }
        return hand;
    }

    private static int visiblePixels(java.awt.image.BufferedImage head, Matrix4f hand) {
        // FirstPersonRenderer eye height, RenderItemBase correction, forge:item/default-tool right hand.
        var model = new Matrix4f().translation(0, -1.67F, 0).mul(hand)
                .translate(0, 0, -0.13F).rotateX((float) -Math.PI / 2)
                .translate(0, 0.25F, 0.5F / 16).rotateY((float) -Math.PI / 2)
                .rotateZ((float) Math.toRadians(55)).scale(0.85F);
        int visible = 0;
        for (int y = 0; y < head.getHeight(); y++) for (int x = 0; x < head.getWidth(); x++) {
            if ((head.getRGB(x, y) >>> 24) == 0) continue;
            var point = model.transformPosition(new Vector3f((x + 0.5F) / head.getWidth() - 0.5F,
                    0.5F - (y + 0.5F) / head.getHeight(), 0));
            double halfHeight = -point.z * Math.tan(Math.toRadians(35));
            if (point.z < -0.05F && Math.abs(point.x) < halfHeight * 16 / 9
                    && Math.abs(point.y) < halfHeight) visible++;
        }
        return visible;
    }
}
