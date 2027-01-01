// Independent required coverage for the source fixture, not an inference from passing logs.
return { Map profile ->
    def keys = ['backpackWithoutCurios', 'colonyWithoutBees', 'spoilageWithoutHeat', 'withRegistrateFixture',
                'withNativeForgeApiFixture', 'withMigratedRegressionFixture', 'withTconCombatFirstFixture',
                'withReachFixture', 'withStaminaFixture'] as Set
    if (profile.keySet() != keys || !profile.values().every { it instanceof Boolean })
        throw new IllegalArgumentException('Native fixture requires the complete parsed Boolean profile')

    // 88 base cases, including the Deep Void surface-biome exclusion test. The
    // native felling reader and both independent cutting providers are always present.
    // BackpackEquipment (3) and Ars inscription (1) require Curios; TreeNest requires Bees (1).
    88 + (profile.backpackWithoutCurios ? 0 : 4) + (profile.colonyWithoutBees ? 0 : 1) +
            (profile.withRegistrateFixture ? 2 : 0) + (profile.withNativeForgeApiFixture ? 2 : 0) +
            (profile.withMigratedRegressionFixture ? 3 : 0) + (profile.withTconCombatFirstFixture ? 3 : 0) +
            (profile.withReachFixture ? 1 : 0) + (profile.withStaminaFixture ? 1 : 0)
}
