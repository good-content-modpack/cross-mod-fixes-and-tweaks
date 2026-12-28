package com.goodcontent.crossmodfixes.tooltipfixture;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import javax.imageio.ImageIO;

final class TooltipFixtureReceipt {
    private static final int CAPTURE_DEADLINE_TICKS = 200;
    private static final byte[] PNG_SIGNATURE = {(byte) 137, 80, 78, 71, 13, 10, 26, 10};
    private final Path file;
    private final int submittedFrame;
    private final CompletableFuture<String> result = new CompletableFuture<>();

    TooltipFixtureReceipt(Path file, int submittedFrame) {
        this.file = file;
        this.submittedFrame = submittedFrame;
        if (Files.isSymbolicLink(file.getParent()) || Files.exists(file, LinkOption.NOFOLLOW_LINKS)) {
            throw new IllegalStateException("Capture requires a fresh fixture path: " + file);
        }
    }

    void complete(boolean success, String details) { result.complete(success ? "" : "Screenshot failed: " + details); }

    boolean ready(int frame) {
        String status = result.getNow(null);
        if (status == null) {
            if (frame - submittedFrame >= CAPTURE_DEADLINE_TICKS) throw new IllegalStateException("Screenshot timed out: " + file);
            return false;
        }
        if (!status.isEmpty()) throw new IllegalStateException(status + " (" + file + ")");
        try {
            if (!Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS) || !isPng(file) || ImageIO.read(file.toFile()) == null) {
                throw new IllegalStateException("Capture callback succeeded without a readable image at " + file);
            }
            return true;
        } catch (IOException invalid) {
            throw new IllegalStateException("Unreadable capture: " + file, invalid);
        }
    }

    private static boolean isPng(Path file) throws IOException {
        try (var input = Files.newInputStream(file, LinkOption.NOFOLLOW_LINKS)) {
            return java.util.Arrays.equals(PNG_SIGNATURE, input.readNBytes(PNG_SIGNATURE.length));
        }
    }

    static void requireUnchanged(Object before, Object after, String fixture) {
        if (!Objects.equals(before, after)) throw new IllegalStateException("Hover changed NBT for " + fixture);
    }
}
