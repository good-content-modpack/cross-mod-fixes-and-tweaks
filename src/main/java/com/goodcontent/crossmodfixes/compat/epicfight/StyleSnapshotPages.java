package com.goodcontent.crossmodfixes.compat.epicfight;

import com.goodcontent.crossmodfixes.compat.epicfight.StyleNetwork.Row;
import com.goodcontent.crossmodfixes.compat.epicfight.StyleNetwork.Snapshot;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;

import static com.goodcontent.crossmodfixes.compat.epicfight.StyleSnapshotLimits.*;

/** An ordered burst of bounded packets; publish on the client only after the final page. */
final class StyleSnapshotPages {
    private static final int FRAME_BYTES = 16; // page index, last flag and collection lengths
    static final int MAX_RESOURCE_ID = 32_767;

    record Page(int index, boolean last, Snapshot contents) {}

    private StyleSnapshotPages() {}

    static void send(Iterator<Row> source, String selected, List<ResourceLocation> motions, Consumer<Page> send) {
        if (motions.size() > MAX_MOTIONS || motions.stream().anyMatch(id -> !encodable(id))
                || motions.stream().mapToLong(StyleSnapshotLimits::idBytes).sum() > BODY_BUDGET / 2) {
            motions = List.of(); // Display only; the server still owns the selected motion list.
        }
        int index = 0;
        var rows = new ArrayList<Row>();
        long available = BODY_BUDGET - FRAME_BYTES - utfBytes(selected)
                - motions.stream().mapToLong(StyleSnapshotLimits::idBytes).sum();
        long maxRow = BODY_BUDGET - FRAME_BYTES - utfBytes("");
        while (source.hasNext()) {
            Row raw = source.next();
            var row = fitRow(raw.id(), raw.name(), raw.sources(), raw.progress(), maxRow);
            if (rows.size() == MAX_ROWS || row.bytes() > available) {
                send.accept(new Page(index++, false, new Snapshot(List.copyOf(rows), selected, motions)));
                rows.clear();
                selected = "";
                motions = List.of();
                available = maxRow;
            }
            rows.add(new Row(raw.id(), row.name(), row.sources(), raw.learned(), row.progress()));
            available -= row.bytes();
        }
        send.accept(new Page(index, true, new Snapshot(List.copyOf(rows), selected, motions)));
    }

    static boolean encodable(ResourceLocation id) {
        return id.getNamespace().length() + 1L + id.getPath().length() <= MAX_RESOURCE_ID;
    }

    static void encode(Page page, FriendlyByteBuf buffer) {
        buffer.writeVarInt(page.index());
        buffer.writeBoolean(page.last());
        Snapshot snapshot = page.contents();
        buffer.writeVarInt(snapshot.rows().size());
        for (Row row : snapshot.rows()) {
            buffer.writeUtf(row.id(), MAX_ID);
            buffer.writeUtf(row.name(), MAX_NAME);
            buffer.writeVarInt(row.sources().size());
            for (var source : row.sources()) buffer.writeResourceLocation(source);
            buffer.writeBoolean(row.learned());
            buffer.writeVarInt(row.progress().size());
            for (var attack : row.progress()) {
                buffer.writeVarInt(attack.slot());
                buffer.writeBoolean(attack.landed());
            }
        }
        buffer.writeUtf(snapshot.selected(), MAX_ID);
        buffer.writeCollection(snapshot.motions(), FriendlyByteBuf::writeResourceLocation);
    }

    static Page decode(FriendlyByteBuf buffer) {
        if (buffer.readableBytes() > BODY_BUDGET) throw new IllegalArgumentException("Oversized style page");
        int index = count(buffer, Integer.MAX_VALUE, "page index");
        boolean last = buffer.readBoolean();
        int size = count(buffer, MAX_ROWS, "moveset page size");
        var rows = new ArrayList<Row>(size);
        for (int i = 0; i < size; i++) {
            String id = buffer.readUtf(MAX_ID);
            String name = buffer.readUtf(MAX_NAME);
            List<ResourceLocation> sources = ids(buffer, count(buffer, MAX_SOURCES, "source count"));
            boolean learned = buffer.readBoolean();
            int attacks = count(buffer, MAX_MOTIONS, "attack count");
            var progress = new ArrayList<StyleProgress>(attacks);
            for (int j = 0; j < attacks; j++) progress.add(new StyleProgress(buffer.readVarInt(), buffer.readBoolean()));
            rows.add(new Row(id, name, sources, learned, List.copyOf(progress)));
        }
        String selected = buffer.readUtf(MAX_ID);
        var motions = ids(buffer, count(buffer, MAX_MOTIONS, "selected moveset size"));
        if (buffer.isReadable() || (index != 0 && (!selected.isEmpty() || !motions.isEmpty() || rows.isEmpty()))) {
            throw new IllegalArgumentException("Invalid style page framing");
        }
        return new Page(index, last, new Snapshot(List.copyOf(rows), selected, motions));
    }

    private static int count(FriendlyByteBuf buffer, int max, String label) {
        int result = buffer.readVarInt();
        if (result < 0 || result > max) throw new IllegalArgumentException("Invalid " + label);
        return result;
    }

    private static List<ResourceLocation> ids(FriendlyByteBuf buffer, int size) {
        var ids = new ArrayList<ResourceLocation>(size);
        for (int i = 0; i < size; i++) ids.add(buffer.readResourceLocation());
        return List.copyOf(ids);
    }

    static final class Reception {
        private ArrayList<Row> rows;
        private Snapshot first;
        private int next;

        Snapshot receive(Page page) {
            if (page.index() == 0) {
                rows = new ArrayList<>();
                first = page.contents();
                next = 0;
            }
            if (rows == null || page.index() != next++) {
                reset();
                return null;
            }
            rows.addAll(page.contents().rows());
            if (!page.last()) return null;
            var completed = new Snapshot(List.copyOf(rows), first.selected(), first.motions());
            reset();
            return completed;
        }

        void reset() {
            rows = null;
            first = null;
            next = 0;
        }
    }
}
