package com.goodcontent.crossmodfixes.compat.epicfight;

import com.goodcontent.crossmodfixes.BetterContentFixes;
import java.util.List;
import net.minecraft.network.Connection;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.capabilities.entitypatch.player.ServerPlayerPatch;

public final class StyleNetwork {
    private static final String VERSION = "4";
    private static final StyleActionGate<Connection> ACTIONS = new StyleActionGate<>();
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(BetterContentFixes.MOD_ID, "fighting_styles"),
            () -> VERSION, VERSION::equals, VERSION::equals);

    public record Row(String id, String name, List<ResourceLocation> sources, boolean learned,
                      List<StyleProgress> progress) {}
    public record Snapshot(List<Row> rows, String selected, List<ResourceLocation> motions) {
        static Snapshot empty() { return new Snapshot(List.of(), "", List.of()); }
    }
    public record Action(String selected) {
        boolean refresh() { return "request".equals(selected); }
        boolean valid() {
            return selected != null && (refresh() || selected.isEmpty() || (selected.length() == 64
                    && selected.chars().allMatch(c -> (c >= '0' && c <= '9') || (c >= 'a' && c <= 'f'))));
        }
    }

    private StyleNetwork() {}

    public static void register() {
        CHANNEL.messageBuilder(StyleSnapshotPages.Page.class, 0, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(StyleSnapshotPages::encode).decoder(StyleSnapshotPages::decode)
                .consumerMainThread((page, context) -> {
                    StyleClientState.receive(page);
                    context.get().setPacketHandled(true);
                }).add();
        CHANNEL.messageBuilder(Action.class, 1, NetworkDirection.PLAY_TO_SERVER)
                .encoder((action, buffer) -> buffer.writeUtf(action.selected(), 64))
                .decoder(buffer -> new Action(buffer.readUtf(64)))
                .consumerNetworkThread((action, context) -> {
                    var ctx = context.get();
                    ctx.setPacketHandled(true);
                    ServerPlayer player = ctx.getSender();
                    String id = action.selected();
                    boolean refresh = action.refresh();
                    if (player == null || !action.valid()) return;
                    var connection = ctx.getNetworkManager();
                    if (!ACTIONS.begin(connection, refresh, System.nanoTime())) return;
                    try {
                        ctx.enqueueWork(() -> {
                            if (player.connection == null || player.connection.player != player) return;
                            var patch = EpicFightCapabilities.getServerPlayerPatch(player);
                            if (patch != null && (refresh || StyleState.select(player, patch, id))) sync(player, patch);
                        }).whenComplete((result, failure) -> ACTIONS.finish(connection, refresh));
                    } catch (RuntimeException rejected) {
                        ACTIONS.finish(connection, refresh);
                        throw rejected;
                    }
                }).add();
    }

    public static void request() { CHANNEL.sendToServer(new Action("request")); }
    public static void select(String id) { CHANNEL.sendToServer(new Action(id)); }

    public static void sync(ServerPlayer player, ServerPlayerPatch patch) {
        var learned = StyleState.learned(player, patch);
        StyleState.restoreEntries(player, patch);
        String selected = StyleState.selected(player, patch);
        var entries = StyleCatalogue.entries(patch);
        var selectedEntry = selected.isEmpty() ? null : StyleCatalogue.get(patch, selected);
        List<ResourceLocation> motions = selectedEntry == null || selectedEntry.animations().size() > StyleSnapshotLimits.MAX_MOTIONS
                ? List.of() : selectedEntry.animations();
        var rows = entries.stream().map(entry -> {
            boolean known = learned.contains(entry.id());
            // Ignore historical item IDs absent from the current registry only for display.
            // Keep the exact saved entry, ID and learned state authoritative.
            var sources = entry.sources().stream()
                    .filter(net.minecraftforge.registries.ForgeRegistries.ITEMS::containsKey).toList();
            return new Row(entry.id(), entry.name(), sources, known,
                    known ? List.of() : StyleState.progress(player, entry));
        }).iterator();
        var target = PacketDistributor.PLAYER.with(() -> player);
        StyleSnapshotPages.send(rows, selected, motions, page -> CHANNEL.send(target, page));
    }
}
