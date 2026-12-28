// Independent required coverage for the source fixture, not an inference from passing logs.
return { Map profile ->
    def keys = ['backpackWithoutCurios', 'colonyWithoutBees', 'spoilageWithoutHeat', 'withRegistrateFixture',
                'withNativeForgeApiFixture', 'withMigratedRegressionFixture', 'withTconCombatFirstFixture'] as Set
    if (profile.keySet() != keys || !profile.values().every { it instanceof Boolean })
        throw new IllegalArgumentException('Native fixture requires the complete parsed Boolean profile')

    // 87 cases in the owner profile before the explicit variants below. In this profile the
    // native felling reader and both independent cutting providers are always present.
    // BackpackEquipment requires Curios (3); TreeNest requires Bees (1). Heat only changes assertions.
    87 + (profile.backpackWithoutCurios ? 0 : 3) + (profile.colonyWithoutBees ? 0 : 1) +
            (profile.withRegistrateFixture ? 2 : 0) + (profile.withNativeForgeApiFixture ? 2 : 0) +
            (profile.withMigratedRegressionFixture ? 3 : 0) + (profile.withTconCombatFirstFixture ? 3 : 0)
}
