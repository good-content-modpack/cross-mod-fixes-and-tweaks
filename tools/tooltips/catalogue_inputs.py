"""Reviewed inputs for the historical tooltip catalogue seed, not runtime qualification."""
from pathlib import Path

ARCHIVES = (
    'ConstructsArsenal-1.20.1-1.0.2.jar',
    'TConstruct-1.20.1-3.11.2.166.jar',
    'Tinker-Things-1.20.1-1.3.3.jar',
    'epicfighttinkercompat-20.2.8-forge-1.20.1.jar',
    'etstlib-3.0.0-beta.20.jar',
    'tinkersweaponry-1.20.1-0.0.5.jar',
)
REGISTRATIONS = (
    ('tcon/slimeknights/tconstruct/tools/TinkerModifiers.java', 'tconstruct'),
    ('extras/com/c2h6s/etstlib/register/EtSTLibModifier.java', 'etstlib'),
    ('extras/com/minhhjjj/epicfighttinkercompat/modifiers/EpicFightModifiers.java', 'epicfighttinkercompat'),
)
COMBAT = Path('kubejs/config/tcon_edps_catalogue.json')


def require_catalogue_inputs(cache, audit, pack):
    jars = tuple(cache / name for name in ARCHIVES)
    registrations = tuple((audit / path, namespace) for path, namespace in REGISTRATIONS)
    combat = pack / COMBAT
    paths = jars + tuple(path for path, _ in registrations) + (combat,)
    missing = [path for path in paths if not path.is_file() or path.is_symlink() or path.stat().st_size == 0]
    if missing:
        details = ', '.join(str(path) for path in missing)
        raise ValueError(f'Tooltip evidence inputs missing/empty (reviewed cache {cache}): {details}')
    return jars, registrations, combat
