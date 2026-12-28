package com.goodcontent.crossmodfixes.compat.moonlightplatform;

import java.io.IOException;
import java.nio.file.ClosedFileSystemException;
import java.nio.file.FileSystemNotFoundException;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class NativeForgeApiArchiveReadTest {
    @Test void rejectsTheFirstEntryPastTheExactLimit() throws IOException {
        var bytes = new java.io.ByteArrayOutputStream();
        try (var zip = new java.util.zip.ZipOutputStream(bytes)) {
            for (int i = 0; i < 20000; i++) {
                zip.putNextEntry(new java.util.zip.ZipEntry("entry-" + i));
                zip.closeEntry();
            }
            zip.finish();
        }
        assertEquals(20000, NativeForgeApiIdentity.entries(bytes.toByteArray()).size());
        var over = new java.io.ByteArrayOutputStream();
        try (var zip = new java.util.zip.ZipOutputStream(over)) {
            for (int i = 0; i < 20001; i++) {
                zip.putNextEntry(new java.util.zip.ZipEntry("entry-" + i));
                zip.closeEntry();
            }
        }
        assertTrue(assertThrows(IOException.class, () -> NativeForgeApiIdentity.entries(over.toByteArray())).getMessage().contains("count budget"));
    }
    @Test void virtualOrDeniedPathsUseTheExistingUnknownIoBranch() {
        var path = Path.of("unused-provider.jar");
        for (RuntimeException failure : List.of(new ClosedFileSystemException(), new FileSystemNotFoundException(), new SecurityException())) {
            IOException rejected = assertThrows(IOException.class, () -> NativeForgeApiIdentity.read(path, actual -> {
                assertSame(path, actual);
                throw failure;
            }));
            assertSame(failure, rejected.getCause());
        }
        assertThrows(IllegalStateException.class, () -> NativeForgeApiIdentity.read(path, actual -> {
            throw new IllegalStateException("not an archive access failure");
        }));
    }
}
