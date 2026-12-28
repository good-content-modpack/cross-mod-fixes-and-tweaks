package com.goodcontent.crossmodfixes.client;

import com.goodcontent.crossmodfixes.BetterContentFixes;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = BetterContentFixes.MOD_ID, value = Dist.CLIENT)
public final class CuttingRenderer {
    private static CuttingRenderer active;
    private final LocalPlayer player;
    private final int slot;
    private final ItemStack tool;
    private final ItemStack input;
    private int age;

    private CuttingRenderer(LocalPlayer player, ItemStack tool, ItemStack input) {
        this.player = player;
        this.slot = player.getInventory().selected;
        this.tool = tool.copy();
        this.input = input.copy();
    }

    public static void start(Player player, ItemStack tool, ItemStack input) {
        Minecraft mc = Minecraft.getInstance();
        if (player == mc.player && mc.options.getCameraType().isFirstPerson()) {
            active = new CuttingRenderer(mc.player, tool, input);
        }
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent event) {
        if (event.phase == TickEvent.Phase.START && active != null
                && (++active.age >= CuttingStroke.TICKS || !active.valid(Minecraft.getInstance()))) {
            active = null;
        }
    }

    private boolean valid(Minecraft mc) {
        if (mc.player != player || mc.getCameraEntity() != player || mc.screen != null
                || !mc.options.getCameraType().isFirstPerson() // Use-release only prevents a new cut, not a committed stroke.
                || !player.isAlive() || player.isSpectator() || player.isUsingItem()
                || player.getInventory().selected != slot || !player.getMainHandItem().is(tool.getItem())) return false;
        // A server debit can arrive before the blade lands. Finish that last stroke only.
        ItemStack held = player.getOffhandItem();
        return held.isEmpty() ? input.getCount() == 1 : ItemStack.isSameItemSameTags(input, held);
    }

    public static boolean render(LocalPlayer player, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
        CuttingRenderer cut = active;
        if (cut == null || player != cut.player) return false;
        Minecraft mc = Minecraft.getInstance();
        if (!cut.valid(mc)) {
            active = null;
            return false;
        }
        boolean right = player.getMainArm() == HumanoidArm.RIGHT;
        float side = right ? 1 : -1;
        CuttingStroke stroke = CuttingStroke.at(cut.age + partialTick, right);
        // Use the real item models without their independent first-person equip/swing transforms.
        var renderer = mc.gameRenderer.itemInHandRenderer;
        pose.pushPose();
        try {
            pose.translate(-side * 0.13f, -0.265f, -0.99f);
            pose.mulPose(Axis.XP.rotationDegrees(20));
            pose.mulPose(Axis.YP.rotationDegrees(-side * 28));
            pose.scale(0.31f, 0.31f, 0.31f);
            renderer.renderItem(player, cut.input, ItemDisplayContext.NONE, false, pose, buffers, light);
        } finally {
            pose.popPose();
        }
        pose.pushPose();
        try {
            pose.translate(stroke.x(), stroke.y(), -0.76f);
            pose.mulPose(Axis.ZP.rotationDegrees(stroke.roll()));
            pose.mulPose(Axis.YP.rotationDegrees(right ? 166 : 14));
            pose.scale(0.44f, 0.44f, 0.44f);
            renderer.renderItem(player, cut.tool, ItemDisplayContext.NONE, false, pose, buffers, light);
        } finally {
            pose.popPose();
        }
        return true;
    }
}
