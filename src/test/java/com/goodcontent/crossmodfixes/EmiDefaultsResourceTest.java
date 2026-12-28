package com.goodcontent.crossmodfixes;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

final class EmiDefaultsResourceTest {
    @Test
    void constructorSeedsBeforeOptionalEmiInitialization() throws IOException {
        String entrypoint = Files.readString(Path.of(
                "src/main/java/com/goodcontent/crossmodfixes/BetterContentFixes.java"));
        String manifest = Files.readString(Path.of("src/main/resources/META-INF/mods.toml"));

        assertTrue(entrypoint.contains("EmiDefaultsBootstrap.seedIfApplicable();"));
        ModDependencyAssertions.assertOptional(manifest, "emi", "[1.1.24,1.2)", "BEFORE", "CLIENT");
        String crlf = manifest.replace("\r\n", "\n").replace("\n", "\r\n");
        ModDependencyAssertions.assertOptional(crlf, "emi", "[1.1.24,1.2)", "BEFORE", "CLIENT");
    }

    @Test
    void bootstrapRequiresClientEmiAndTconstruct() throws IOException {
        String bootstrap = Files.readString(Path.of(
                "src/main/java/com/goodcontent/crossmodfixes/compat/emi/EmiDefaultsBootstrap.java"));

        assertTrue(bootstrap.contains("FMLEnvironment.dist != Dist.CLIENT"));
        assertTrue(bootstrap.contains("!ModList.get().isLoaded(\"emi\")"));
        assertTrue(bootstrap.contains("!ModList.get().isLoaded(\"tconstruct\")"));
    }
}
