"""Read actual Forge discovery and Mixin registration before superseding upstream hooks."""
import tomllib

_PROVIDER_IDS = {
    'better_compat_fixes.mixins.json': 'better_compat_fixes',
    'cross_mod_fixes.mixins.json': 'cross_mod_fixes',
}


def require_forge_registration(entries, config):
    if config not in _PROVIDER_IDS:
        raise ValueError(f'Unsupported production config: {config}')
    if not {'META-INF/MANIFEST.MF', 'META-INF/mods.toml'} <= entries.keys():
        raise ValueError('Replacement provider lacks Forge discovery or manifest registration')
    metadata = tomllib.loads(entries['META-INF/mods.toml'].decode('utf-8'))
    mods = metadata.get('mods')
    if metadata.get('modLoader') != 'javafml' or not isinstance(metadata.get('loaderVersion'), str) or not (
            isinstance(mods, list) and len(mods) == 1 and mods[0].get('modId') == _PROVIDER_IDS[config]):
        raise ValueError('Wrong Forge replacement provider identity')

    logical = []
    for line in entries['META-INF/MANIFEST.MF'].splitlines():
        if not line:
            break  # Only main manifest attributes register mixins.
        if line.startswith(b' '):
            if not logical:
                raise ValueError('Invalid manifest continuation')
            logical[-1] += line[1:]
        else:
            logical.append(line)
    attributes = {}
    for line in logical:
        name, separator, value = line.partition(b': ')
        name = name.lower()
        if not name or not separator or name in attributes:
            raise ValueError('Invalid or ambiguous main manifest attributes')
        attributes[name] = value
    registered = [name.strip() for name in attributes.get(b'mixinconfigs', b'').decode('utf-8').split(',')]
    if registered.count(config) != 1:
        raise ValueError(f'Expected one main-manifest registration for {config}')
