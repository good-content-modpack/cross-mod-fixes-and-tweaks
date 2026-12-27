import groovy.json.JsonOutput
import groovy.json.JsonSlurper

// Writer and effective-input gate share one reviewed world profile, not one file's spelling.
def flat = [layers: [[block: 'minecraft:bedrock', height: 1], [block: 'minecraft:dirt', height: 2],
                     [block: 'minecraft:grass_block', height: 1]], biome: 'minecraft:plains',
            lakes: false, features: false, structure_overrides: []]
def defaults = '# Nonshipping deterministic authored-scene fixture.\n' +
        'level-type=minecraft:flat\ngenerate-structures=false\nlevel-seed=0\n' +
        'generator-settings=' + JsonOutput.toJson(flat) + '\n'
Closure validate = { byte[] body ->
    def effective = new Properties()
    effective.load(new ByteArrayInputStream(body))
    if (effective.getProperty('level-name', 'world') != 'world' ||
            effective.getProperty('level-type') != 'minecraft:flat' ||
            !'false'.equalsIgnoreCase(effective.getProperty('generate-structures')) ||
            effective.getProperty('level-seed') != '0')
        throw new IllegalArgumentException('Native fixture requires world, minecraft:flat, no structures, and seed 0')
    def generator = effective.getProperty('generator-settings')
    if (generator == null || new JsonSlurper().parseText(generator) != flat)
        throw new IllegalArgumentException('Native fixture requires the reviewed no-feature flat generator settings')
}
return [defaults: defaults, validate: validate]
