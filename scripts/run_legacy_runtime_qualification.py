"""Production entry point around the independently frozen upstream runtime v1 builder."""
from pathlib import Path
import argparse
import tempfile
from urllib.request import Request

from build_upstream_startup_overrides import legacy  # Loads only the exact pinned helper bytes.
from pinned_https import open_pinned_https, valid_origin
from qualification_bundle import ensure_originals
from runtime_provider_registration import require_forge_registration
import build_upstream_runtime_overrides_v2 as current

SPEC_SHA256 = 'caa9067b44e3e8f119cad614dc133f3e1df69ffe6fdc523c1c2df3232517d378'


def checked_spec():
    data = legacy.read_file(legacy.SPEC, legacy.MAX_JSON)
    legacy.digest_matches(data, SPEC_SHA256)
    return data


def fetch(destination):
    spec = legacy.parse_json(checked_spec())
    def download(item):
        request = Request(item['url'], headers={'User-Agent': 'BetterContent-local-pinned-input/1'})
        with open_pinned_https(request, timeout=20) as response:
            legacy.require(valid_origin(response.geturl()), 'unreviewed redirect')
            data = response.read(legacy.MAX_ARCHIVE + 1)
        legacy.require(len(data) <= legacy.MAX_ARCHIVE, 'download size limit')
        return data
    return ensure_originals(legacy.regular_path(destination), spec['artifacts'], download,
                            legacy.read_file, legacy.digest_matches)


def build(inputs, output, provider):
    inputs, output = map(legacy.regular_path, (inputs, output))
    legacy.require(inputs != output and inputs not in output.parents and output not in inputs.parents, 'disjoint trees required')
    spec_data = checked_spec()
    spec = legacy.parse_json(spec_data)
    provider_data = current.read_file(provider)
    _, entries = current.archive(provider_data)
    config_name = spec['required_compat']['config']
    require_forge_registration(entries, config_name)
    legacy.require(isinstance(current.parse_json(entries[config_name]), dict), 'Compat config must be a JSON object')
    current.inventory(provider_data)
    # Both legacy spec reads see the same private, immutable snapshot. Apply the registration
    # check and the legacy class digests to the same provider bytes too, without rewriting inputs.
    with tempfile.TemporaryDirectory(prefix='.v1-input-snapshot-', dir=output.parent) as owned:
        root = Path(owned)
        snapshot = root / 'spec.json'
        snapshot.write_bytes(spec_data)
        snapshot.chmod(0o400)
        provider_snapshot = root / 'provider.jar'
        provider_snapshot.write_bytes(provider_data)
        provider_snapshot.chmod(0o400)
        captured_inputs = root / 'originals'
        captured_inputs.mkdir()
        for artifact in spec['artifacts']:
            name = artifact['input']
            body = current.read_file(inputs / name)
            current.digest_matches(body, artifact['sha256'])
            current.digest_matches(body, artifact['sha1'], 'sha1')
            current.inventory(body)
            target = captured_inputs / name
            target.write_bytes(body)
            target.chmod(0o400)
        return legacy.build(captured_inputs, output, provider_snapshot, snapshot)


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--ensure-originals', type=Path)
    parser.add_argument('--inputs', type=Path)
    parser.add_argument('--output', type=Path)
    parser.add_argument('--compat-jar', type=Path)
    opts = parser.parse_args()
    if opts.ensure_originals is not None and not any((opts.inputs, opts.output, opts.compat_jar)):
        print(fetch(opts.ensure_originals))
    elif opts.ensure_originals is None and all((opts.inputs, opts.output, opts.compat_jar)):
        print(legacy.json.dumps(build(opts.inputs, opts.output, opts.compat_jar), sort_keys=True))
    else:
        parser.error('choose --ensure-originals or --inputs/--output/--compat-jar')
