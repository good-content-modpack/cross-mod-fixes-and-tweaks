package com.goodcontent.crossmodfixes.compat;

import com.goodcontent.crossmodfixes.BetterContentFixes;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.registries.ForgeRegistries;
import untamedwilds.entity.ComplexMob;
import untamedwilds.util.EntityDataHolder;

@PrefixGameTestTemplate(false)
public final class UntamedClientEntityDataGameTests {

    @GameTest(templateNamespace = BetterContentFixes.MOD_ID, template = "empty", batch = "migrated_compat")
    public static void absentWhaleSpeciesLoadsBundledDefinitionWithoutReplacingCachedData(GameTestHelper helper) {
        EntityType<?> whale = ForgeRegistries.ENTITY_TYPES.getValue(new ResourceLocation("untamedwilds", "baleen_whale"));
        helper.assertTrue(whale != null && whale != EntityType.PIG, "Pinned whale registry fixture must exist");
        EntityDataHolder previous = ComplexMob.ENTITY_DATA_HASH.get(whale);
        helper.assertTrue(UntamedClientEntityData.load(whale, Dist.DEDICATED_SERVER, true) == null,
                "A dedicated process must not synthesize client species data");
        helper.assertTrue(UntamedClientEntityData.load(EntityType.PIG, Dist.CLIENT, true) == null,
                "Foreign entity types must not receive Untamed data");
        EntityDataHolder decoded = UntamedClientEntityData.load(whale, Dist.CLIENT, true);
        helper.assertTrue(decoded != null && !decoded.getSpeciesData().isEmpty(), "Client fallback must still decode real bundled whale data");
        helper.assertTrue(UntamedClientEntityData.load(whale, Dist.CLIENT, true) == decoded, "Client fallback must preserve cached identity");
        helper.assertTrue(UntamedClientEntityData.load(whale, Dist.CLIENT, false) == null,
                "A logical server must not see client fallback even in the same physical process");
        helper.assertTrue(ComplexMob.ENTITY_DATA_HASH.get(whale) == previous && ComplexMob.getEntityData(whale) == previous,
                "Client replacement data must not enter the provider's shared registry");
        helper.succeed();
    }
}
