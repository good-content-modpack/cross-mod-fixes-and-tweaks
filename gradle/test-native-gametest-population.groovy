// Offline unit checks for the fixture population; no Gradle configuration or launch.
Closure count = new GroovyShell().evaluate(new File('gradle/native-gametest-population.groovy'))
def defaultProfile = [backpackWithoutCurios: false, colonyWithoutBees: false, spoilageWithoutHeat: false,
                      withRegistrateFixture: false, withNativeForgeApiFixture: false,
                      withMigratedRegressionFixture: false, withTconCombatFirstFixture: false,
                      withReachFixture: false, withStaminaFixture: false]
assert count(defaultProfile + [withReachFixture: true]) == 93
assert count(defaultProfile + [withStaminaFixture: true]) == 93
assert count(defaultProfile + [withReachFixture: true, withStaminaFixture: true]) == 94
assert count(defaultProfile) == 92
assert count(defaultProfile + [backpackWithoutCurios: true]) == 88
assert count(defaultProfile + [colonyWithoutBees: true]) == 91
assert count(defaultProfile + [backpackWithoutCurios: true, colonyWithoutBees: true]) == 87
assert count(defaultProfile + [spoilageWithoutHeat: true]) == 92
assert count(defaultProfile + [withRegistrateFixture: true, withNativeForgeApiFixture: true,
                               withMigratedRegressionFixture: true, withTconCombatFirstFixture: true]) == 102
for (Map invalid : [defaultProfile.findAll { key, value -> key != 'backpackWithoutCurios' },
                    defaultProfile + [backpackWithoutCurios: 'ture'], defaultProfile + [extra: false]]) {
    boolean rejected = false
    try { count(invalid) } catch (IllegalArgumentException expected) { rejected = true }
    assert rejected
}
println 'Native GameTest population: 12 unit cases passed'
