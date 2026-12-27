package com.goodcontent.crossmodfixes.gametest;

import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.storage.LevelResource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.UUID;

/** Narrow guard for fixtures that intentionally write outside a single structure. */
public final class DisposableGameTestWorld {
    private static final String PROPERTY = "cross_mod_fixes.disposableGameTestDirectory";
    private static final String MARKER = ".cross_mod_fixes-owned-gametest";

    private DisposableGameTestWorld() {}

    private static final String REQUIRED = "Destructive fixture requires a fresh repo-owned headless GameTest world; use runGameTestServer";

    private static boolean owned(ServerLevel level) {
        var server = level.getServer();
        return server instanceof GameTestServer && ownsWorld(System.getProperty(PROPERTY), server.getWorldPath(LevelResource.ROOT));
    }

    public static void require(GameTestHelper helper) { helper.assertTrue(owned(helper.getLevel()), REQUIRED); }

    static void require(ServerLevel level) {
        if (!owned(level)) throw new IllegalStateException(REQUIRED);
    }

    static boolean ownsWorld(String configuredRoot, Path world) {
        if (configuredRoot == null || configuredRoot.isBlank()) return false;
        try {
            Path root = Path.of(configuredRoot).toRealPath();
            if (root.getFileName() == null) return false;
            String token = root.getFileName().toString();
            if (!UUID.fromString(token).toString().equals(token)) return false;
            Path marker = root.resolve(MARKER);
            return root.equals(world.toRealPath().getParent())
                    && Files.isRegularFile(marker, LinkOption.NOFOLLOW_LINKS)
                    && token.equals(Files.readString(marker));
        } catch (IOException | IllegalArgumentException unavailable) {
            return false;
        }
    }
}
