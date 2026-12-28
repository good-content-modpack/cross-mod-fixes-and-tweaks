package com.goodcontent.crossmodfixes.compat.bumblezone;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.*;

class BumblezoneManualPathTest {
    @Test void filesystemRootParentFailsWithTheReviewedPathDiagnostic(@TempDir Path temporary) {
        var rootFile = temporary.toAbsolutePath().getRoot().resolve("general.toml");
        var failure = assertThrows(IllegalStateException.class, () -> BumblezoneManualReload.validatedPath(rootFile));
        assertTrue(failure.getMessage().contains("Unreviewed manual config path"));
    }
    @Test void rejectsAmbiguousSpellingAndSymlinksBeforeOpeningOrWatching(@TempDir Path root) throws Exception {
        root = root.toRealPath();
        Path config = root.resolve("the_bumblezone/general.toml");
        assertEquals(config, BumblezoneManualReload.validatedPath(config));
        Path ambiguous = root.resolve("missing/../the_bumblezone/general.toml");
        assertEquals(config, ambiguous.normalize());
        assertThrows(IllegalArgumentException.class, () -> BumblezoneManualReload.validatedPath(ambiguous));
        Files.createSymbolicLink(config.getParent(), root.resolve("elsewhere"));
        assertThrows(IllegalArgumentException.class, () -> BumblezoneManualReload.validatedPath(config));
        assertFalse(Files.exists(config));
    }
}
