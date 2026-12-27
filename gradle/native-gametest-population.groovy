// Independent required coverage for the source fixture, not an inference from passing logs.
return { Map profile ->
    def keys = ['backpackWithoutCurios', 'colonyWithoutBees', 'spoilageWithoutHeat', 'withRegistrateFixture',
                'withNativeForgeApiFixture', 'withMigratedRegressionFixture', 'withTconCombatFirstFixture'] as Set
    if (profile.keySet() != keys || !profile.values().every { it instanceof Boolean })
        throw new IllegalArgumentException('Native fixture requires the complete parsed Boolean profile')

    // 86 unconditional cases. BackpackEquipmentGameTests requires Curios (3 cases);
    // TreeNestGameTests requires Complicated Bees (1). The Heat scenario changes assertions, not registration.
    86 + (profile.backpackWithoutCurios ? 0 : 3) + (profile.colonyWithoutBees ? 0 : 1) +
            (profile.withRegistrateFixture ? 2 : 0) + (profile.withNativeForgeApiFixture ? 2 : 0) +
            (profile.withMigratedRegressionFixture ? 3 : 0) + (profile.withTconCombatFirstFixture ? 3 : 0)
}
