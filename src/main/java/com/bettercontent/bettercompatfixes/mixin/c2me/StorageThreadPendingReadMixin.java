package com.bettercontent.bettercompatfixes.mixin.c2me;

import com.bettercontent.bettercompatfixes.compat.PendingChunkReadSnapshots;
import net.minecraft.nbt.CompoundTag;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** The replacement worker bypasses vanilla IOWorkerPendingReadMixin. */
@Pseudo
@Mixin(targets = "com.ishland.c2me.rewrites.chunkio.common.C2MEStorageThread", remap = false)
public abstract class StorageThreadPendingReadMixin {
    // In alpha.13 the first completion is a deletion. The second publishes
    // a cached CompoundTag still owned by the writer. Leave disk reads alone.
    @ModifyArg(method = "handlePendingReads()Z", index = 0, require = 1, allow = 1,
            at = @At(value = "INVOKE", ordinal = 1,
                    target = "Ljava/util/concurrent/CompletableFuture;complete(Ljava/lang/Object;)Z"))
    private Object better_compat_fixes$detachCachedRead(Object value) {
        return PendingChunkReadSnapshots.detach((CompoundTag) value);
    }
}
