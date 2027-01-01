package com.goodcontent.crossmodfixes;

import com.llamalad7.mixinextras.MixinExtrasBootstrap;
import com.goodcontent.crossmodfixes.client.DashClient;
import com.goodcontent.crossmodfixes.client.ParCoolPlayerRendering;
import com.goodcontent.crossmodfixes.client.starcatcher.RodTips;
import com.goodcontent.crossmodfixes.compat.AmbientSurfaceSpawnControl;
import com.goodcontent.crossmodfixes.compat.CuriosSlotPolicy;
import com.goodcontent.crossmodfixes.compat.FarmlandTrampleProtection;
import com.goodcontent.crossmodfixes.compat.ExtendedItemPickup;
import com.goodcontent.crossmodfixes.compat.FluidMixBlocker;
import com.goodcontent.crossmodfixes.compat.DynamicTreesUnsupportedTreeFallover;
import com.goodcontent.crossmodfixes.compat.DecorativeVegetationTrample;
import com.goodcontent.crossmodfixes.compat.DynamicTreesSoilAliases;
import com.goodcontent.crossmodfixes.compat.VoidWormSpawnRemoval;
import com.goodcontent.crossmodfixes.compat.ThirstLootModifierCompat;
import com.goodcontent.crossmodfixes.compat.emi.EmiDefaultsBootstrap;
import com.goodcontent.crossmodfixes.compat.epicfight.DodgePolicy;
import com.goodcontent.crossmodfixes.compat.epicfight.StyleEvents;
import com.goodcontent.crossmodfixes.compat.epicfight.StyleNetwork;
import com.goodcontent.crossmodfixes.compat.plugin.BetterContentMixinPlugin;
import com.goodcontent.crossmodfixes.config.BcFixesConfig;
import com.goodcontent.crossmodfixes.config.BcFixesClientConfig;
import com.goodcontent.crossmodfixes.gametest.AmbientSurfaceSpawnGameTests;
import com.goodcontent.crossmodfixes.gametest.DaylightProtectionGameTests;
import com.goodcontent.crossmodfixes.gametest.Weather2LoadedChunkGameTests;
import com.goodcontent.crossmodfixes.gametest.ForgeEndertechChunkReadyGameTests;
import com.goodcontent.crossmodfixes.gametest.DecorativeVegetationTrampleGameTests;
import com.goodcontent.crossmodfixes.gametest.DynamicTreesUnsupportedTreeGameTests;
import com.goodcontent.crossmodfixes.gametest.FarmlandTrampleProtectionGameTests;
import com.goodcontent.crossmodfixes.gametest.ExtendedItemPickupGameTests;
import com.goodcontent.crossmodfixes.gametest.FluidMixBlockerGameTests;
import com.goodcontent.crossmodfixes.gametest.SophisticatedBarrelHopperGameTests;
import com.goodcontent.crossmodfixes.gametest.VanillaBoatGameTests;
import com.goodcontent.crossmodfixes.gametest.WaterWheelCurrentGameTests;
import com.goodcontent.crossmodfixes.learning.CustomControlEpisodeGameTests;
import com.goodcontent.crossmodfixes.compat.sleeping.SleepTimelapseEventGameTests;
import com.goodcontent.crossmodfixes.gametest.OptionalIntegrationGameTests;
import com.goodcontent.crossmodfixes.gametest.PotionStructureSanitizerGameTests;
import com.goodcontent.crossmodfixes.learning.ParCoolControlLearning;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.RegisterGameTestsEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.fml.loading.FMLLoader;

@Mod(BetterContentFixes.MOD_ID)
public final class BetterContentFixes {
    public static final String MOD_ID = "cross_mod_fixes";

    public BetterContentFixes() {
        MixinExtrasBootstrap.init();
        if (ModList.get().isLoaded("epicfight")) {
            StyleNetwork.register();
            MinecraftForge.EVENT_BUS.register(StyleEvents.class);
            if (ModList.get().isLoaded("parcool")) {
                com.goodcontent.crossmodfixes.compat.stamina.SharedStamina.register();
                MinecraftForge.EVENT_BUS.register(DodgePolicy.class);
                if (FMLEnvironment.dist == Dist.CLIENT) MinecraftForge.EVENT_BUS.register(ParCoolPlayerRendering.class);
            }
            if (FMLEnvironment.dist == Dist.CLIENT && ModList.get().isLoaded("starcatcher")) {
                MinecraftForge.EVENT_BUS.register(RodTips.class);
            }
        }
        EmiDefaultsBootstrap.seedIfApplicable();
        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, BcFixesConfig.SPEC);
        ModLoadingContext.get().registerConfig(ModConfig.Type.CLIENT, BcFixesClientConfig.SPEC);
        final var modEventBus = FMLJavaModLoadingContext.get().getModEventBus();
        if (ModList.get().isLoaded("dynamictrees")) {
            com.goodcontent.crossmodfixes.compat.DynamicTreesHardnessSync.register(modEventBus);
        }
        if (ModList.get().isLoaded("thirst")) {
            ThirstLootModifierCompat.register(modEventBus);
        }
        if (ModList.get().isLoaded("born_in_chaos_v1")) {
            com.goodcontent.crossmodfixes.compat.caravan.CaravanProcessors.register(modEventBus);
        }
        if (ModList.get().isLoaded("ars_nouveau")) {
            com.goodcontent.crossmodfixes.compat.arsnouveau.InventoryInscription.register(modEventBus);
        }
        com.goodcontent.crossmodfixes.tconstruct.TypedKnapping.register(modEventBus);
        VoidWormSpawnRemoval.SERIALIZERS.register(modEventBus);
        com.goodcontent.crossmodfixes.deepvoid.DeepVoidStructures.register(modEventBus);
        com.goodcontent.crossmodfixes.deepvoid.DeepVoidCompassNetwork.register();
        if (ModList.get().isLoaded("the_deep_void")) {
            MinecraftForge.EVENT_BUS.register(com.goodcontent.crossmodfixes.deepvoid.DeepVoidCompassSearch.class);
        }
        if (ModList.get().isLoaded("dynamictrees")) {
            modEventBus.addListener(DynamicTreesSoilAliases::onCommonSetup);
        }
        modEventBus.addListener(com.goodcontent.crossmodfixes.compat.SpoilageReuse::setup);
        modEventBus.addListener(this::onRegisterGameTests);
        MinecraftForge.EVENT_BUS.register(FarmlandTrampleProtection.class);
        MinecraftForge.EVENT_BUS.register(AmbientSurfaceSpawnControl.class);
        if (ModList.get().isLoaded("dynamicwaters") && ModList.get().isLoaded("thalassophobia")) {
            MinecraftForge.EVENT_BUS.register(com.goodcontent.crossmodfixes.compat.RiverFishSpawns.class);
        }
        MinecraftForge.EVENT_BUS.register(FluidMixBlocker.class);
        MinecraftForge.EVENT_BUS.register(DecorativeVegetationTrample.class);
        MinecraftForge.EVENT_BUS.register(ExtendedItemPickup.class);
        if (ModList.get().isLoaded("dynamictrees")) {
            MinecraftForge.EVENT_BUS.register(DynamicTreesUnsupportedTreeFallover.class);
        }
        if (ModList.get().isLoaded("sophisticatedbackpacks")) {
            MinecraftForge.EVENT_BUS.register(com.goodcontent.crossmodfixes.compat.BackpackArmorPolicy.class);
        }
        if (ModList.get().isLoaded("curios") && ModList.get().isLoaded("sophisticatedbackpacks")) {
            MinecraftForge.EVENT_BUS.register(CuriosSlotPolicy.class);
            MinecraftForge.EVENT_BUS.register(com.goodcontent.crossmodfixes.compat.BackpackEquipmentPolicy.class);
        }
        if (ModList.get().isLoaded("parcool")) {
            MinecraftForge.EVENT_BUS.register(ParCoolControlLearning.class);
            if (FMLEnvironment.dist == Dist.CLIENT) MinecraftForge.EVENT_BUS.register(DashClient.class);
        }

    }

    private void onRegisterGameTests(final RegisterGameTestsEvent event) {
        if (ModList.get().isLoaded("sophisticatedbackpacks")) {
            event.register(com.goodcontent.crossmodfixes.gametest.BackpackArmorGameTests.class);
        }
        if (ModList.get().isLoaded("curios") && ModList.get().isLoaded("sophisticatedbackpacks")) {
            event.register(com.goodcontent.crossmodfixes.gametest.BackpackEquipmentGameTests.class);
        }
        if (BetterContentMixinPlugin.supportsPrettyPipesPneumatic(FMLLoader.getLoadingModList())) {
            event.register(com.goodcontent.crossmodfixes.gametest.PrettyPipesPneumaticGameTests.class);
        }
        if (ModList.get().getModContainerById("the_deep_void")
                .filter(mod -> mod.getModInfo().getVersion().toString().equals("1.99.6")).isPresent()) {
            event.register(com.goodcontent.crossmodfixes.gametest.DeepVoidFallBoundaryGameTests.class);
            event.register(com.goodcontent.crossmodfixes.gametest.DeepVoidEntranceGameTests.class);
        }
        if (ModList.get().getModContainerById("wom")
                .filter(mod -> mod.getModInfo().getVersion().toString().equals("2.0.171")).isPresent()) {
            event.register(com.goodcontent.crossmodfixes.gametest.SaulomonkSpawnGameTests.class);
        }
        event.register(AmbientSurfaceSpawnGameTests.class);
        // Forge filters @GameTest by namespace, but registers @BeforeBatch/@AfterBatch
        // unconditionally. A consumer's isolated game-test run must not install our time hooks.
        String namespaces = System.getProperty("forge.enabledGameTestNamespaces", "");
        if (namespaces.isBlank() || java.util.Arrays.stream(namespaces.split(",")).map(String::trim).anyMatch(MOD_ID::equals)) {
            event.register(DaylightProtectionGameTests.class);
        }
        if (ModList.get().isLoaded("weather2")) {
            event.register(Weather2LoadedChunkGameTests.class);
        }
        if (ModList.get().isLoaded("sereneseasons") && BetterContentMixinPlugin.supportsSeasonalWeather2(FMLLoader.getLoadingModList())) {
            event.register(Weather2LoadedChunkGameTests.Seasonal.class);
        }
        if (BetterContentMixinPlugin.supportsForgeEndertechReadiness(FMLLoader.getLoadingModList())) {
            event.register(ForgeEndertechChunkReadyGameTests.class);
        }
        event.register(DecorativeVegetationTrampleGameTests.class);
        event.register(ExtendedItemPickupGameTests.class);
        event.register(FarmlandTrampleProtectionGameTests.class);
        event.register(FluidMixBlockerGameTests.class);
        event.register(com.goodcontent.crossmodfixes.gametest.OffhandBlockPlacementGameTests.class);
        if (ModList.get().isLoaded("farmersdelight")) {
            event.register(com.goodcontent.crossmodfixes.gametest.OffhandBlockPlacementGameTests.Farmers.class);
        }
        if (ModList.get().isLoaded("kaleidoscope_cookery")) {
            event.register(com.goodcontent.crossmodfixes.gametest.OffhandBlockPlacementGameTests.Cookery.class);
        }
        event.register(com.goodcontent.crossmodfixes.gametest.TypedKnappingGameTests.class);
        if (ModList.get().isLoaded("quark") && ModList.get().isLoaded("rbp") && ModList.get().isLoaded("unearthed")) {
            event.register(com.goodcontent.crossmodfixes.gametest.LadderRunGameTests.class);
        }
        event.register(VanillaBoatGameTests.class);
        if (ModList.get().isLoaded("starcatcher")) {
            event.register(com.goodcontent.crossmodfixes.gametest.SpoilageReuseGameTests.class);
        }
        if (ModList.get().isLoaded("create")) {
            event.register(WaterWheelCurrentGameTests.class);
        }
        event.register(OptionalIntegrationGameTests.class);
        if (ModList.get().isLoaded("epicfight")) {
            event.register(com.goodcontent.crossmodfixes.gametest.StyleComboGameTests.class);
        }
        event.register(PotionStructureSanitizerGameTests.class);
        event.register(CustomControlEpisodeGameTests.class);
        event.register(SleepTimelapseEventGameTests.class);
        if (ModList.get().isLoaded("dynamictrees")) {
            event.register(DynamicTreesUnsupportedTreeGameTests.class);
            if (Boolean.getBoolean("cross_mod_fixes.fellingWearFixture") && ModList.get().isLoaded("tconstruct")) {
                event.register(com.goodcontent.crossmodfixes.gametest.DynamicTreesFellingWearGameTests.class);
            }
        }
        if (ModList.get().isLoaded("sophisticatedstorage")) {
            event.register(SophisticatedBarrelHopperGameTests.class);
        }
    }
}
