// Offline unit checks for the fixture population; no Gradle configuration or launch.
Closure count = new GroovyShell().evaluate(new File('gradle/native-gametest-population.groovy'))
def defaultProfile = [backpackWithoutCurios: false, colonyWithoutBees: false, spoilageWithoutHeat: false,
                      withRegistrateFixture: false, withNativeForgeApiFixture: false,
                      withMigratedRegressionFixture: false, withTconCombatFirstFixture: false]
assert count(defaultProfile) == 91
assert count(defaultProfile + [backpackWithoutCurios: true]) == 88
assert count(defaultProfile + [colonyWithoutBees: true]) == 90
assert count(defaultProfile + [backpackWithoutCurios: true, colonyWithoutBees: true]) == 87
assert count(defaultProfile + [spoilageWithoutHeat: true]) == 91
assert count(defaultProfile + [withRegistrateFixture: true, withNativeForgeApiFixture: true,
                               withMigratedRegressionFixture: true, withTconCombatFirstFixture: true]) == 101
for (Map invalid : [defaultProfile.findAll { key, value -> key != 'backpackWithoutCurios' },
                    defaultProfile + [backpackWithoutCurios: 'ture'], defaultProfile + [extra: false]]) {
    boolean rejected = false
    try { count(invalid) } catch (IllegalArgumentException expected) { rejected = true }
    assert rejected
}
println 'Native GameTest population: 9 unit cases passed'
