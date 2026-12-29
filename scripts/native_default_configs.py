#!/usr/bin/env python3
"""Validate the frozen three-file snapshot and prepare nonshipping cold-launch defaults."""
import argparse
from datetime import datetime, timezone
import hashlib
import json
import os
from pathlib import Path
import re
import subprocess
import uuid

APPROVED = {
    'config/adpother-common.toml': 'd255babc81f6729ce3442522c76cab2a05f960b496f292fdc0371af69745f514',
    'config/forgeendertech-common.toml': 'e3c7fbcf2865785d6dd5ec72b3db1abae3e7ba6376bd3aecc0472586ed21b6ad',
    'config/sophisticatedcore-common.toml': '4f57715393772dce976ebfea3e78378a44ee7fc2fce8975d4811c40b8f9ddbd3',
}


class FixtureError(RuntimeError):
    pass


def digest(data):
    return hashlib.sha256(data).hexdigest()


def git_environment(inherited=None):
    # -C is not a repository boundary when GIT_DIR/INDEX/config are inherited.
    source = os.environ if inherited is None else inherited
    isolated = {key: value for key, value in source.items() if not key.upper().startswith('GIT_')}
    isolated['GIT_CONFIG_NOSYSTEM'] = '1'
    isolated['GIT_CONFIG_GLOBAL'] = os.devnull
    return isolated


def git(root, *args):
    result = subprocess.run(['git', '-C', str(root), *args], capture_output=True, env=git_environment())
    if result.returncode:
        raise FixtureError('Missing/untracked authoritative input or unavailable Git HEAD')
    return result.stdout


ANIMAL = 'config/adpother/Sources/animal_dying.cfg'
ANIMAL_SHA = '3f37f06db18a8cf5d60250956270a4ba0eb7747212bd9871514c9fdc1a6e40ab'


def authority(root, approved=APPROVED):
    result = {}
    for name, expected in approved.items():
        path = root / name
        if not path.is_file() or path.is_symlink():
            raise FixtureError('Missing or symlinked authoritative input: ' + name)
        git(root, 'ls-files', '--error-unmatch', name)
        blob = git(root, 'show', 'HEAD:' + name)
        if digest(blob) != expected or path.read_bytes() != blob:
            raise FixtureError('Authoritative tracked HEAD/working bytes mismatch: ' + name)
        result[name] = {'sha256': expected, 'git_blob': git(root, 'rev-parse', 'HEAD:' + name).decode().strip()}
    return {'root_head': git(root, 'rev-parse', 'HEAD').decode().strip(), 'files': result}


def create_snapshot(root, destination):
    origin = authority(root)
    destination.mkdir(parents=True, exist_ok=False)
    for name in APPROVED:
        target = destination / name
        target.parent.mkdir(parents=True, exist_ok=True)
        with target.open('xb') as stream:
            stream.write((root / name).read_bytes())
        target.chmod(0o444)
    with (destination / 'origin.json').open('x') as stream:
        json.dump(origin, stream, indent=2)
        stream.write('\n')
    (destination / 'origin.json').chmod(0o444)


def validate_snapshot(root, snapshot):
    current = authority(root)
    names = {p.relative_to(snapshot).as_posix() for p in snapshot.rglob('*') if p.is_file()}
    if names != set(APPROVED) | {'origin.json'} or any(p.is_symlink() for p in snapshot.rglob('*')):
        raise FixtureError('Snapshot must contain exactly the three allowlisted inputs and origin.json')
    origin = json.loads((snapshot / 'origin.json').read_text())
    if set(origin['files']) != set(APPROVED) or not re.fullmatch(r'(?:[0-9a-f]{40}|[0-9a-f]{64})', origin['root_head']):
        raise FixtureError('Snapshot origin allowlist/immutable HEAD mismatch')
    if git(root, 'cat-file', '-t', origin['root_head']).strip() != b'commit':
        raise FixtureError('Snapshot origin must identify a Git commit')
    for name, expected in APPROVED.items():
        if digest((snapshot / name).read_bytes()) != expected or origin['files'][name] != current['files'][name]:
            raise FixtureError('Immutable snapshot/provenance mismatch: ' + name)
        if digest(git(root, 'show', origin['root_head'] + ':' + name)) != expected:
            raise FixtureError('Snapshot original tracked HEAD mismatch: ' + name)
    return current, origin


def complete_native_defaults(data):
    """Preseed the 33 true defaults otherwise appended one save at a time during registry setup."""
    import tomllib
    items = tomllib.loads(data.decode())['common']['enabledItems']
    additions = []
    for mod, tiers, extras in (
        ('sophisticatedbackpacks', ('starter', '1', '2', '3', '4'),
         ('mob_catcher_upgrade', 'advanced_mob_catcher_upgrade', 'sleeping_upgrade')),
        ('sophisticatedstorage', ('1', '1_plus', '2', '3', '4', '5'),
         ('copper_tank', 'iron_tank', 'gold_tank', 'diamond_tank', 'netherite_tank')),
    ):
        additions.extend(f'{mod}:{item}|true' for item in extras)
        for index, tier in enumerate(tiers):
            start = 'starter_tier' if tier == 'starter' else 'tier_' + tier
            additions.extend(f'{mod}:stack_upgrade_{start}_to_tier_{end}_conversion|true'
                             for end in tiers[index + 1:])
    if len({item.split('|')[0] for item in items + additions}) != len(items) + 33:
        raise FixtureError('Sophisticated Core native default overlap or count drift')
    return ('[common]\nenabledItems = ' + json.dumps(items + additions) + '\n').encode()


def complete_adpother_defaults(data):
    # Forge corrects both missing keys at startup, racing the config watcher
    # against AdPother's first creation of its per-source files.
    header = b'\n[GasExplosions]\n'
    if data.count(header) != 1 or b'waterPollution' in data or b'hostileMobImpacts' in data:
        raise FixtureError('AdPother native default overlap or layout drift')
    return data.replace(header, b'#Whether pollution affects water\nwaterPollution = true\n'
                        b'#Enables or disables pollution impacts on hostile mobs (buffs by default)\n'
                        b'hostileMobImpacts = true\n' + header)


def prepare(root, snapshot, run, base, *, complete=False):
    root, snapshot = root.resolve(), snapshot.resolve()
    # Validate the configured native destination before any fixture writes.
    if run.is_symlink() or run.resolve().parent != base.resolve() or base.name != 'gametest' or base.parent.name != 'build':
        raise FixtureError('Refusing nonconfigured UUID native destination')
    try:
        uuid.UUID(run.name)
    except ValueError as failure:
        raise FixtureError('Native directory is not a UUID') from failure
    current, origin = validate_snapshot(root, snapshot)
    targets = {}
    if complete:
        # Avoid first-write/reload races in the AdPother source loader.
        current = authority(root, {**APPROVED, ANIMAL: ANIMAL_SHA})
    for name, source in current['files'].items():
        expected = source['sha256']
        target = run / name
        if any(parent.is_symlink() for parent in (target, *target.parents) if parent.is_relative_to(run)):
            raise FixtureError('Symlinked native config destination')
        before = target.read_bytes() if target.exists() else None
        if before is not None and digest(before) != expected:
            raise FixtureError('Existing native input differs; bytes preserved: ' + name)
        data = ((root if name == ANIMAL else snapshot) / name).read_bytes()
        if digest(data) != expected:
            raise FixtureError('Native source changed: ' + name)
        if complete and name in ('config/sophisticatedcore-common.toml', 'config/adpother-common.toml'):
            if before is not None:
                raise FixtureError('Completion requires a fresh native config destination')
            data = (complete_adpother_defaults(data) if name == 'config/adpother-common.toml'
                    else complete_native_defaults(data))
        targets[name] = (target, before, data)
    records = []
    for name, (target, before, data) in targets.items():
        target.parent.mkdir(parents=True, exist_ok=True)
        try:
            with target.open('xb') as stream:
                stream.write(data)
        except FileExistsError:
            # Do not overwrite an existing file, even if another actor created it after preflight.
            pass
        after = target.read_bytes()
        if after != data or (before is not None and after != before):
            raise FixtureError('Native config changed or mismatched; not overwritten: ' + name)
        records.append({'source': name, 'source_sha256': current['files'][name]['sha256'], 'git_blob': current['files'][name]['git_blob'],
                        'destination': str(target.resolve()), 'before_sha256': digest(before) if before is not None else None,
                        'after_sha256': digest(after), 'existing_bytes_preserved': before is not None})
    receipt = {'phase': 'prepared before native launch', 'utc': datetime.now(timezone.utc).isoformat(),
               'actual_configured_run': str(run.resolve()),
               'authority': current, 'immutable_snapshot_origin': origin, 'inputs': records}
    with (run / 'native-default-config-inputs.json').open('x') as stream:
        json.dump(receipt, stream, indent=2)
        stream.write('\n')
    return receipt


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument('action', choices=['snapshot', 'prepare'])
    parser.add_argument('--root', required=True, type=Path)
    parser.add_argument('--snapshot', required=True, type=Path)
    parser.add_argument('--run', type=Path)
    parser.add_argument('--base', type=Path)
    parser.add_argument('--complete-native-defaults', action='store_true')
    args = parser.parse_args()
    if args.action == 'snapshot':
        create_snapshot(args.root, args.snapshot)
    else:
        if args.run is None or args.base is None:
            parser.error('prepare requires --run and --base')
        prepare(args.root, args.snapshot, args.run, args.base, complete=args.complete_native_defaults)


if __name__ == '__main__':
    main()
