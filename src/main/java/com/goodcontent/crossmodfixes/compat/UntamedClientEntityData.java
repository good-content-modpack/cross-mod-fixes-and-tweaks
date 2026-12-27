package com.goodcontent.crossmodfixes.compat;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.registries.ForgeRegistries;
import untamedwilds.util.EntityDataHolder;

/** Supplies Untamed Wilds' bundled entity definitions when its server-only loader is absent on a client. */
public final class UntamedClientEntityData {
    private static final ClientEntityDataCache<EntityType<?>, EntityDataHolder> CLIENT_DATA = new ClientEntityDataCache<>();

    private UntamedClientEntityData() {
    }

    public static EntityDataHolder load(final EntityType<?> type) {
        var dist = FMLEnvironment.dist;
        return load(type, dist, dist == Dist.CLIENT && ClientThread.isCurrent());
    }

    private static final class ClientThread {
        private static boolean isCurrent() {
            // Entity construction on the client packet/render executor is safe even before a world is set.
            // The integrated logical server has a different executor in the same physical process.
            var client = net.minecraft.client.Minecraft.getInstance();
            return client != null && client.isSameThread();
        }
    }

    static EntityDataHolder load(final EntityType<?> type, final Dist dist, boolean logicalClient) {
        return CLIENT_DATA.load(type, dist, logicalClient, UntamedClientEntityData::decode);
    }

    private static EntityDataHolder decode(final EntityType<?> type) {
        final ResourceLocation id = ForgeRegistries.ENTITY_TYPES.getKey(type);
        if (id == null || !"untamedwilds".equals(id.getNamespace())) return null;
        final String resource = "/data/untamedwilds/entities/" + id.getPath() + ".json";
        try (InputStream input = EntityDataHolder.class.getResourceAsStream(resource)) {
            if (input == null) return null;
            final JsonElement json = JsonParser.parseReader(new InputStreamReader(input, StandardCharsets.UTF_8));
            return EntityDataHolder.CODEC.parse(JsonOps.INSTANCE, json).result()
                    .orElseThrow(() -> new IllegalStateException("Cannot decode Untamed Wilds entity data " + resource));
        } catch (IOException error) {
            throw new IllegalStateException("Cannot load Untamed Wilds entity data for " + id, error);
        }
    }
}
