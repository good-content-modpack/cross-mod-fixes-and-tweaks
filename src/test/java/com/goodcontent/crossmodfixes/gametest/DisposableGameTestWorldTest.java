package com.goodcontent.crossmodfixes.gametest;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

final class DisposableGameTestWorldTest {
    @TempDir Path project;

    @Test void onlyMarkedNativeRunCanSupplyTheWorld() throws Exception {
        Path ordinary = Files.createDirectories(project.resolve("run-gametest/world"));
        Path sentinel = Files.writeString(ordinary.resolve("level.dat"), "retain me");
        String token = UUID.randomUUID().toString();
        Path root = Files.createDirectories(project.resolve("build/gametest").resolve(token));
        Path nativeWorld = Files.createDirectory(root.resolve("world"));
        Path marker = root.resolve(".cross_mod_fixes-owned-gametest");

        assertFalse(DisposableGameTestWorld.ownsWorld(null, ordinary));
        assertFalse(DisposableGameTestWorld.ownsWorld(root.toString(), nativeWorld));
        Files.writeString(marker, "stale marker");
        assertFalse(DisposableGameTestWorld.ownsWorld(root.toString(), nativeWorld));
        Files.writeString(marker, token);
        assertTrue(DisposableGameTestWorld.ownsWorld(root.toString(), nativeWorld));
        assertFalse(DisposableGameTestWorld.ownsWorld(root.toString(), ordinary));
        assertFalse(DisposableGameTestWorld.ownsWorld(ordinary.getParent().toString(), ordinary));
        assertEquals("retain me", Files.readString(sentinel));
    }
}
