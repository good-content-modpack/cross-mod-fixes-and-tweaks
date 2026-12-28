package com.goodcontent.crossmodfixes.compat;

import java.util.concurrent.locks.ReentrantReadWriteLock;
import java.util.function.Supplier;

/** The chunk system may keep admitting work throughout save/close, before final cleanup. */
final class GenerationLifecycle {
    private final ReentrantReadWriteLock gate = new ReentrantReadWriteLock(true);
    private Object owner;
    private Runnable cleanup;

    void start(Object server, Runnable initialize) {
        gate.writeLock().lock();
        try {
            if (owner != null) throw new IllegalStateException("Previous Lost Cities server is still open");
            initialize.run();
            owner = server;
        } finally { gate.writeLock().unlock(); }
    }

    <T> T generate(Object server, Supplier<T> work) {
        gate.readLock().lock();
        try {
            if (owner == null || owner != server) throw new IllegalStateException("Lost Cities generation belongs to a closed server");
            return work.get();
        } finally { gate.readLock().unlock(); }
    }

    void deferCleanup(Object server, Runnable action) {
        // Only the owning Forge server thread assigns this callback. Do not close admission yet:
        // Minecraft's subsequent stopServer must be free to finish and persist pending chunks.
        gate.readLock().lock();
        try {
            if (owner == null || owner != server || cleanup != null) throw new IllegalStateException("Invalid Lost Cities stop lifecycle");
            cleanup = action;
        } finally { gate.readLock().unlock(); }
    }

    void close(Object server) {
        gate.writeLock().lock();
        try {
            if (owner != server) return;
            owner = null;
            Runnable action = cleanup;
            cleanup = null;
            if (action != null) action.run();
        } finally { gate.writeLock().unlock(); }
    }
}
