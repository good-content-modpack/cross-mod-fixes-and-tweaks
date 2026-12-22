package com.bettercontent.bettercompatfixes.compat.epicfight;

import com.bettercontent.bettercompatfixes.BetterContentFixes;
import java.util.ArrayList;
import java.util.List;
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
    private static final int MAX_PREVIEW_MOTIONS = 4096;
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(BetterContentFixes.MOD_ID, "fighting_styles"),
            () -> VERSION, VERSION::equals, VERSION::equals);

    public record Row(String id, String name, List<ResourceLocation> sources, boolean learned,
                      List<StyleProgress> progress) {}
    public record Snapshot(List<Row> rows, String selected, List<ResourceLocation> motions) {
        static Snapshot empty() { return new Snapshot(List.of(), "", List.of()); }
    }
    public record Action(String selected) {}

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
                .consumerMainThread((action, context) -> {
                    ServerPlayer player = context.get().getSender();
                    context.get().enqueueWork(() -> {
                        if (player == null) return;
                        var patch = EpicFightCapabilities.getServerPlayerPatch(player);
                        if (patch == null) return;
                        if (!action.selected().equals("request")) StyleState.select(player, patch, action.selected());
                        sync(player, patch);
                    });
                    context.get().setPacketHandled(true);
                }).add();
    }

    public static void request() { CHANNEL.sendToServer(new Action("request")); }
    public static void select(String id) { CHANNEL.sendToServer(new Action(id)); }

    public static void sync(ServerPlayer player, ServerPlayerPatch patch) {
        var learned = StyleState.learned(player, patch);
        StyleState.restoreEntries(player, patch);
        var rows = new ArrayList<Row>();
        for (var entry : StyleCatalogue.entries(patch)) {
            boolean known = learned.contains(entry.id());
            rows.add(new Row(entry.id(), entry.name(), List.copyOf(entry.sources()), known,
                    known ? List.of() : StyleState.progress(player, entry)));
        }
        String selected = StyleState.selected(player, patch);
        var entry = selected.isEmpty() ? null : StyleCatalogue.get(patch, selected);
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new Snapshot(List.copyOf(rows), selected,
                entry == null || entry.animations().size() > MAX_PREVIEW_MOTIONS ? List.of() : entry.animations()));
    }

    private static void encodeSnapshot(Snapshot snapshot, FriendlyByteBuf buffer) {
        buffer.writeVarInt(snapshot.rows().size());
        for (var row : snapshot.rows()) {
            buffer.writeUtf(row.id(), 64);
            buffer.writeUtf(row.name(), 120);
            buffer.writeVarInt(row.sources().size());
            for (var source : row.sources()) buffer.writeResourceLocation(source);
            buffer.writeBoolean(row.learned());
            buffer.writeVarInt(row.progress().size());
            for (var attack : row.progress()) {
                buffer.writeVarInt(attack.slot());
                buffer.writeBoolean(attack.landed());
            }
        }
        buffer.writeUtf(snapshot.selected(), 64);
        buffer.writeCollection(snapshot.motions(), FriendlyByteBuf::writeResourceLocation);
    }

    private static Snapshot decodeSnapshot(FriendlyByteBuf buffer) {
        int size = buffer.readVarInt();
        if (size < 0 || size > 4096) throw new IllegalArgumentException("Invalid moveset catalogue size");
        var rows = new ArrayList<Row>(size);
        for (int i = 0; i < size; i++) {
            String id = buffer.readUtf(64);
            String name = buffer.readUtf(120);
            int sourceCount = buffer.readVarInt();
            if (sourceCount < 0 || sourceCount > 512) throw new IllegalArgumentException("Invalid source count");
            var sources = new ArrayList<ResourceLocation>(sourceCount);
            for (int j = 0; j < sourceCount; j++) sources.add(buffer.readResourceLocation());
            boolean learned = buffer.readBoolean();
            int attacks = buffer.readVarInt();
            if (attacks < 0 || attacks > MAX_PREVIEW_MOTIONS) throw new IllegalArgumentException("Invalid attack count");
            var progress = new ArrayList<StyleProgress>(attacks);
            for (int j = 0; j < attacks; j++) progress.add(new StyleProgress(buffer.readVarInt(), buffer.readBoolean()));
            rows.add(new Row(id, name, List.copyOf(sources), learned, List.copyOf(progress)));
        }
        String selected = buffer.readUtf(64);
        int count = buffer.readVarInt();
        if (count < 0 || count > MAX_PREVIEW_MOTIONS) throw new IllegalArgumentException("Invalid selected moveset size");
        var motions = new ArrayList<ResourceLocation>(count);
        for (int i = 0; i < count; i++) motions.add(buffer.readResourceLocation());
        return new Snapshot(List.copyOf(rows), selected, List.copyOf(motions));
    }
}
