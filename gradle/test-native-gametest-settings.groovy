// Offline unit checks: no generated fixture files and no Gradle or Minecraft launch.
def settings = new GroovyShell().evaluate(new File('gradle/native-gametest-settings.groovy'))
def baseline = settings.defaults
def check = { String text -> settings.validate.call(text.getBytes('ISO-8859-1')) }
check(baseline)
check(baseline + '# preserved operator settings\r\nonline-mode=true\r\nlevel-name=world\r\n')
check('generate-structures=true\n' + baseline)
for (String invalid : [baseline + 'generate-structures=true\n', baseline + 'level-type=minecraft:normal\n',
                       baseline + 'level-name=../real-world\n', baseline + 'level-seed=123\n',
                       baseline.replace('"features":false', '"features":true'),
                       baseline.replace('"structure_overrides":[]', '"structure_overrides":["minecraft:villages"]'),
                       baseline.readLines().findAll { !it.startsWith('generator-settings') }.join('\n'),
                       baseline + 'generator-settings=not-json\n']) {
    boolean rejected = false
    try { check(invalid) } catch (RuntimeException expected) { rejected = true }
    assert rejected: 'expected rejection for ' + invalid
}
println 'Native GameTest settings: 11 unit cases passed'
