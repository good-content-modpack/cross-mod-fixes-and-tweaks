package com.goodcontent.crossmodfixes.mixin.patchouli;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import vazkii.patchouli.common.book.BookRegistry;
import vazkii.patchouli.xplat.XplatModContainer;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.SequenceInputStream;
import java.io.UncheckedIOException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/** Skip only the exact legacy DT Ars Nouveau definition, not a repaired datapack book at the same ID. */
@Mixin(value = BookRegistry.class, remap = false)
public abstract class BookRegistryMixin {
    @Unique private static final ResourceLocation OBSOLETE_DT_ARS_GUIDE =
            ResourceLocation.fromNamespaceAndPath("dtarsnouveau", "guide");
    @Unique private static final String OBSOLETE_SHA = "032438400b9fe26e3f56465c8c9221a7cbbe6262988795a3f0cc7328db6d052d";

    @WrapMethod(method = "loadBook", remap = false, require = 1)
    private void betterContentFixes$skipOnlyObsoleteDtArsGuide(XplatModContainer owner, ResourceLocation id,
            InputStream stream, boolean external, Operation<Void> original) {
        if (!OBSOLETE_DT_ARS_GUIDE.equals(id)) {
            original.call(owner, id, stream, external);
            return;
        }
        try {
            byte[] prefix = stream.readNBytes(81); // Pinned obsolete definition is exactly 80 bytes.
            if (prefix.length == 80 && OBSOLETE_SHA.equals(HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(prefix)))) {
                stream.close();
                return;
            }
            original.call(owner, id, new SequenceInputStream(new ByteArrayInputStream(prefix), stream), external);
        } catch (IOException unreadable) {
            throw new UncheckedIOException("Could not read Patchouli definition " + id, unreadable);
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException(impossible);
        }
    }
}
