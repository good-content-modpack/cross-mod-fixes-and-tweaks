package com.goodcontent.crossmodfixes.compat.epicfight;

import com.goodcontent.crossmodfixes.compat.epicfight.StyleNetwork.Row;
import io.netty.buffer.Unpooled;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class StyleSnapshotPagesTest {
    @Test void oneOverThePageCountPreservesAllRowsAndSelection() {
        for (int count : new int[] {4096, 4097}) {
            var rows = IntStream.range(0, count).mapToObj(i -> new Row("id" + i, "Name", List.of(), i == 4095,
                    List.of())).toList();
            var animation = new ResourceLocation("example", "attack");
            var actual = pages(rows, "id4095", List.of(animation));
            assertEquals(count == 4096 ? 1 : 2, actual.size());
            var receiver = new StyleSnapshotPages.Reception();
            for (var page : actual.subList(0, actual.size() - 1)) assertNull(receiver.receive(roundTrip(page)));
            var complete = receiver.receive(roundTrip(actual.get(actual.size() - 1)));
            assertEquals(rows, complete.rows());
            assertEquals("id4095", complete.selected());
            assertEquals(List.of(animation), complete.motions());
        }
    }

    @Test void byteBudgetPaginatesAndOversizedHistoricalRowsKeepTheirIdentity() {
        var sources = IntStream.range(0, 513).mapToObj(i -> new ResourceLocation("example", "old_" + i)).toList();
        var progress = IntStream.range(0, 4097).mapToObj(i -> new StyleProgress(i, false)).toList();
        var first = new Row("restored", "x".repeat(121), sources, true, progress);
        var rows = IntStream.range(0, 60).mapToObj(i -> i == 0 ? first : new Row("id" + i, "Name", sources,
                false, progress)).toList();
        var pages = pages(rows, "restored", List.of());
        assertTrue(pages.size() > 1);
        var receiver = new StyleSnapshotPages.Reception();
        for (var page : pages.subList(0, pages.size() - 1)) assertNull(receiver.receive(roundTrip(page)));
        var completed = receiver.receive(roundTrip(pages.get(pages.size() - 1)));
        assertEquals(rows.stream().map(Row::id).toList(), completed.rows().stream().map(Row::id).toList());
        assertEquals("restored", completed.selected());
        assertEquals("x".repeat(120), completed.rows().get(0).name());
        assertTrue(completed.rows().get(0).learned());
        assertEquals(512, completed.rows().get(0).sources().size());
        assertEquals(4096, completed.rows().get(0).progress().size());
        assertEquals(513, first.sources().size());
        assertEquals(4097, first.progress().size());
    }

    @Test void incompleteOrCrossConnectionBurstsCannotReplaceTheClientSnapshot() {
        var receiver = new StyleSnapshotPages.Reception();
        var start = new StyleSnapshotPages.Page(0, false, StyleNetwork.Snapshot.empty());
        var skipped = new StyleSnapshotPages.Page(2, true, StyleNetwork.Snapshot.empty());
        var end = new StyleSnapshotPages.Page(1, true, StyleNetwork.Snapshot.empty());
        assertNull(receiver.receive(start));
        assertNull(receiver.receive(skipped));
        assertNull(receiver.receive(end));
        assertNull(receiver.receive(start));
        receiver.reset();
        assertNull(receiver.receive(end));
        var replacement = new StyleNetwork.Snapshot(List.of(), "new", List.of());
        assertEquals(replacement, receiver.receive(roundTrip(new StyleSnapshotPages.Page(0, true, replacement))));
    }

    private static List<StyleSnapshotPages.Page> pages(List<Row> rows, String selected, List<ResourceLocation> motions) {
        var pages = new ArrayList<StyleSnapshotPages.Page>();
        StyleSnapshotPages.send(rows.iterator(), selected, motions, pages::add);
        return pages;
    }

    private static StyleSnapshotPages.Page roundTrip(StyleSnapshotPages.Page page) {
        var buffer = new FriendlyByteBuf(Unpooled.buffer());
        try {
            StyleSnapshotPages.encode(page, buffer);
            assertTrue(buffer.readableBytes() <= StyleSnapshotLimits.BODY_BUDGET);
            var decoded = StyleSnapshotPages.decode(buffer);
            assertEquals(page, decoded);
            return decoded;
        } finally {
            buffer.release();
        }
    }
}
