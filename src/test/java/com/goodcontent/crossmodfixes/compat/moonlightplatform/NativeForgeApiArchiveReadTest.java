package com.goodcontent.crossmodfixes.compat.moonlightplatform;

import java.io.IOException;
import java.nio.file.ClosedFileSystemException;
import java.nio.file.FileSystemNotFoundException;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class NativeForgeApiArchiveReadTest {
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
