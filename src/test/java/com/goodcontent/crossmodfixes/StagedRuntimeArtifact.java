package com.goodcontent.crossmodfixes;

import java.nio.file.Files;
import java.nio.file.Path;
import java.io.IOException;
import java.util.zip.ZipFile;

/** Test-only binding to the one declared stageRuntimeJar output, never guessed from a version. */
final class StagedRuntimeArtifact {
    private StagedRuntimeArtifact() {}

    static Path path() {
        String configured = System.getProperty("bc.perspective.runtimeJar", "");
        if (configured.isBlank()) throw new IllegalStateException("Set -Dbc.perspective.runtimeJar to the exact staged runtime artifact");
        Path path = Path.of(configured).toAbsolutePath().normalize();
        if (!Files.isRegularFile(path)) throw new IllegalStateException("Missing configured staged runtime artifact: " + path);
        return path;
    }

    static ZipFile open() throws IOException { return new ZipFile(path().toFile()); }
}
