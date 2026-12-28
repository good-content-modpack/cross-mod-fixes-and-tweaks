package com.goodcontent.crossmodfixes.compat.bumblezone;

import com.electronwill.nightconfig.core.UnmodifiableConfig;
import com.electronwill.nightconfig.core.io.ConfigWriter;
import com.electronwill.nightconfig.core.io.WritingException;
import com.electronwill.nightconfig.core.io.WritingMode;
import java.io.Writer;
import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.PosixFileAttributeView;
import java.nio.file.attribute.PosixFileAttributes;
import java.nio.file.attribute.FileTime;
import java.util.Objects;

/** Serializes with the original writer, then publishes a complete inode to both original watchers. */
public final class AtomicConfigWriter implements ConfigWriter {
    private final ConfigWriter delegate;
    private final Path target;
    private final Notifier notifier;
    @FunctionalInterface interface Notifier { void modified(Path target) throws IOException; }

    public AtomicConfigWriter(ConfigWriter delegate, Path target) {
        this(delegate, target, AtomicConfigWriter::notifyWatchers);
    }

    AtomicConfigWriter(ConfigWriter delegate, Path target, Notifier notifier) {
        this.delegate = Objects.requireNonNull(delegate);
        this.notifier = Objects.requireNonNull(notifier);
        this.target = checkedPath(target);
        // Forge creates the default file during its original read, after constructing the writer.
        if (!Files.notExists(this.target, LinkOption.NOFOLLOW_LINKS)) ordinary(this.target);
    }

    private static Path checkedPath(Path path) {
        Path absolute = path.toAbsolutePath().normalize();
        for (Path part = absolute; part != null; part = part.getParent())
            if (Files.isSymbolicLink(part)) throw new IllegalArgumentException("Symlink config write path: " + part);
        return absolute;
    }

    private static Path ordinary(Path path) {
        Path absolute = checkedPath(path);
        if (!Files.isRegularFile(absolute, LinkOption.NOFOLLOW_LINKS))
            throw new IllegalArgumentException("Atomic config target must already be an ordinary file: " + absolute);
        return absolute;
    }

    @Override public void write(UnmodifiableConfig config, Writer writer) {
        delegate.write(config, writer);
    }

    @Override public void write(UnmodifiableConfig config, Path path, WritingMode mode, Charset charset) {
        if (mode != WritingMode.REPLACE || !ordinary(path).equals(target))
            throw new IllegalArgumentException("Unreviewed atomic config write mode/path");
        Path temporary = null;
        try {
            temporary = Files.createTempFile(target.getParent(), ".bc-atomic-config-", ".tmp");
            delegate.write(config, temporary, WritingMode.REPLACE, charset);
            ordinary(target);
            try (var channel = FileChannel.open(temporary, StandardOpenOption.WRITE)) {
                var original = Files.getFileAttributeView(target, PosixFileAttributeView.class, LinkOption.NOFOLLOW_LINKS);
                if (original != null) retainAccess(original.readAttributes(), Files.getFileAttributeView(
                        temporary, PosixFileAttributeView.class, LinkOption.NOFOLLOW_LINKS));
                channel.force(true);
            }
            ordinary(target);
            // Deliberately no truncating fallback: unsupported/failed atomic replacement fails closed.
            Files.move(temporary, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException | RuntimeException failure) {
            throw new WritingException("Atomic Bumblezone config publication failed; retained temp=" + temporary, failure);
        }
        try {
            notifier.modified(target);
        } catch (IOException | RuntimeException failure) {
            throw new WritingException("Atomic Bumblezone config published at " + target
                    + "; watcher notification failed, reload state unknown", failure);
        }
    }

    static void retainAccess(PosixFileAttributes old, PosixFileAttributeView temporary) throws IOException {
        var attrs = temporary.readAttributes();
        if (!old.group().equals(attrs.group())) temporary.setGroup(old.group());
        if (!old.owner().equals(attrs.owner())) temporary.setOwner(old.owner());
        temporary.setPermissions(old.permissions());
        var applied = temporary.readAttributes();
        if (!old.owner().equals(applied.owner()) || !old.group().equals(applied.group())
                || !old.permissions().equals(applied.permissions())) throw new IOException("Atomic replacement cannot preserve POSIX access");
    }

    private static void notifyWatchers(Path target) throws IOException {
        // NightConfig 3.6.4 watches ENTRY_MODIFY, not atomic rename/ENTRY_CREATE.
        Files.setLastModifiedTime(target, FileTime.fromMillis(Files.getLastModifiedTime(target).toMillis() + 1));
    }
}
