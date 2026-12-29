package com.goodcontent.crossmodfixes.mixin.c2me;

import com.goodcontent.crossmodfixes.compat.PendingChunkReadSnapshots;
import net.minecraft.nbt.CompoundTag;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.Redirect;
import java.util.concurrent.ConcurrentLinkedQueue;

/** The replacement worker bypasses vanilla IOWorkerPendingReadMixin. */
@Pseudo
@Mixin(targets = "com.ishland.c2me.rewrites.chunkio.common.C2MEStorageThread", remap = false)
public abstract class StorageThreadPendingReadMixin {
    // alpha.13 samples isEmpty BEFORE enqueueing. If the worker drains the
    // last entry and parks between those operations, this producer and every
    // later one skip wakeUp(). Always take the existing post-add notify path
    // for reads, both write overloads and executor tasks. The worker still
    // checks the real queues under its wait monitor in hasPendingTasks().
    @Redirect(method = {
            "getChunkData(JLnet/minecraft/nbt/StreamTagVisitor;)Ljava/util/concurrent/CompletableFuture;",
            "setChunkData(JLnet/minecraft/nbt/CompoundTag;)V",
            "setChunkData(J[B)V",
            "lambda$new$0(Ljava/lang/Runnable;)V"
    }, require = 4, allow = 4,
            at = @At(value = "INVOKE", target = "Ljava/util/concurrent/ConcurrentLinkedQueue;isEmpty()Z"))
    private boolean cross_mod_fixes$alwaysNotifyAfterEnqueue(ConcurrentLinkedQueue<?> queue) {
        return true;
    }

    // In alpha.13 the first completion is a deletion. The second publishes
    // a cached CompoundTag still owned by the writer. Leave disk reads alone.
    @ModifyArg(method = "handlePendingReads()Z", index = 0, require = 1, allow = 1,
            at = @At(value = "INVOKE", ordinal = 1,
                    target = "Ljava/util/concurrent/CompletableFuture;complete(Ljava/lang/Object;)Z"))
    private Object cross_mod_fixes$detachCachedRead(Object value) {
        return PendingChunkReadSnapshots.detach((CompoundTag) value);
    }
}
