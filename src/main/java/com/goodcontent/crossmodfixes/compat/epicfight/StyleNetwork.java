package com.goodcontent.crossmodfixes.compat.epicfight;

import com.goodcontent.crossmodfixes.BetterContentFixes;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.Connection;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.capabilities.entitypatch.player.ServerPlayerPatch;

public final class StyleNetwork {
    private static final String VERSION = "3";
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
        CHANNEL.messageBuilder(Snapshot.class, 0, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(StyleNetwork::encodeSnapshot).decoder(StyleNetwork::decodeSnapshot)
                .consumerMainThread((snapshot, context) -> {
                    context.get().enqueueWork(() -> StyleClientState.receive(snapshot));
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
        long previewBytes = motions.stream().mapToLong(StyleSnapshotLimits::idBytes).sum();
        if (previewBytes > StyleSnapshotLimits.BODY_BUDGET / 2) {
            motions = List.of();
            previewBytes = 0;
        }
        long available = StyleSnapshotLimits.BODY_BUDGET - 10 - StyleSnapshotLimits.utfBytes(selected) - previewBytes;
        // Preserve the selected row first, then learned entries. Keep the original UI
        // order of whichever rows fit and never change the server-owned unlocks.
        var prioritized = entries.stream().sorted(java.util.Comparator.comparingInt(entry ->
                entry.id().equals(selected) ? 0 : learned.contains(entry.id()) ? 1 : 2)).toList();
        var included = new java.util.HashMap<String, Row>();
        for (var entry : prioritized) {
            if (included.size() >= StyleSnapshotLimits.MAX_ROWS || available < 21) break;
            boolean known = learned.contains(entry.id());
            var row = StyleSnapshotLimits.fitRow(entry.id(), entry.name(), entry.sources(),
                    known ? List.of() : StyleState.progress(player, entry), available);
            if (row == null) continue;
            included.put(entry.id(), new Row(entry.id(), row.name(), row.sources(), known, row.progress()));
            available -= row.bytes();
        }
        var rows = entries.stream().map(entry -> included.get(entry.id())).filter(java.util.Objects::nonNull).toList();
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new Snapshot(rows, selected, motions));
    }

    private static void encodeSnapshot(Snapshot snapshot, FriendlyByteBuf buffer) {
        buffer.writeVarInt(snapshot.rows().size());
        for (var row : snapshot.rows()) {
            buffer.writeUtf(row.id(), StyleSnapshotLimits.MAX_ID);
            buffer.writeUtf(row.name(), StyleSnapshotLimits.MAX_NAME);
            buffer.writeVarInt(row.sources().size());
            for (var source : row.sources()) buffer.writeResourceLocation(source);
            buffer.writeBoolean(row.learned());
            buffer.writeVarInt(row.progress().size());
            for (var attack : row.progress()) {
                buffer.writeVarInt(attack.slot());
                buffer.writeBoolean(attack.landed());
            }
        }
        buffer.writeUtf(snapshot.selected(), StyleSnapshotLimits.MAX_ID);
        buffer.writeCollection(snapshot.motions(), FriendlyByteBuf::writeResourceLocation);
    }

    private static Snapshot decodeSnapshot(FriendlyByteBuf buffer) {
        int size = buffer.readVarInt();
        if (size < 0 || size > StyleSnapshotLimits.MAX_ROWS) throw new IllegalArgumentException("Invalid moveset catalogue size");
        var rows = new ArrayList<Row>(size);
        for (int i = 0; i < size; i++) {
            String id = buffer.readUtf(StyleSnapshotLimits.MAX_ID);
            String name = buffer.readUtf(StyleSnapshotLimits.MAX_NAME);
            int sourceCount = buffer.readVarInt();
            if (sourceCount < 0 || sourceCount > StyleSnapshotLimits.MAX_SOURCES) throw new IllegalArgumentException("Invalid source count");
            var sources = new ArrayList<ResourceLocation>(sourceCount);
            for (int j = 0; j < sourceCount; j++) sources.add(buffer.readResourceLocation());
            boolean learned = buffer.readBoolean();
            int attacks = buffer.readVarInt();
            if (attacks < 0 || attacks > StyleSnapshotLimits.MAX_MOTIONS) throw new IllegalArgumentException("Invalid attack count");
            var progress = new ArrayList<StyleProgress>(attacks);
            for (int j = 0; j < attacks; j++) progress.add(new StyleProgress(buffer.readVarInt(), buffer.readBoolean()));
            rows.add(new Row(id, name, List.copyOf(sources), learned, List.copyOf(progress)));
        }
        String selected = buffer.readUtf(StyleSnapshotLimits.MAX_ID);
        int count = buffer.readVarInt();
        if (count < 0 || count > StyleSnapshotLimits.MAX_MOTIONS) throw new IllegalArgumentException("Invalid selected moveset size");
        var motions = new ArrayList<ResourceLocation>(count);
        for (int i = 0; i < count; i++) motions.add(buffer.readResourceLocation());
        return new Snapshot(List.copyOf(rows), selected, List.copyOf(motions));
    }
}
