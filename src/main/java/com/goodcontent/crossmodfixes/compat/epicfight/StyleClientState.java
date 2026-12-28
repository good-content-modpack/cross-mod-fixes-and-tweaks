package com.goodcontent.crossmodfixes.compat.epicfight;

import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import com.goodcontent.crossmodfixes.BetterContentFixes;

@Mod.EventBusSubscriber(modid = BetterContentFixes.MOD_ID, value = Dist.CLIENT)
public final class StyleClientState {
    private static final StyleSnapshotPages.Reception PAGES = new StyleSnapshotPages.Reception();
    private static StyleNetwork.Snapshot snapshot = StyleNetwork.Snapshot.empty();
    private StyleClientState() {}

    public static StyleNetwork.Snapshot snapshot() { return snapshot; }

    static void receive(StyleSnapshotPages.Page page) {
        var update = PAGES.receive(page);
        if (update == null) return;
        snapshot = update;
        if (Minecraft.getInstance().screen instanceof StyleScreen screen) screen.refresh();
    }

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        PAGES.reset();
        snapshot = StyleNetwork.Snapshot.empty();
    }
}
