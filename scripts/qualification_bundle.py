"""Complete cache publication and receipt-bound snapshots; no runtime acceptance claim."""
from __future__ import annotations

import errno
import hashlib
import json
import os
from pathlib import Path
import tempfile
import uuid


def _basename(name):
    if not isinstance(name, str) or not name or any(c in name for c in ('/', '\\', '\x00')) or name in ('.', '..'):
        raise ValueError(f'Invalid bundle filename: {name!r}')
    return name


def ensure_originals(directory, items, download, read, digest_matches):
    """Reuse only an exact verified inventory. Failed fetch evidence stays off the final path."""
    directory = Path(directory)
    names = {_basename(item['input']) for item in items}
    if not names or len(names) != len(items):
        raise ValueError('Empty or duplicate originals inventory')

    def verify(item, data):
        digest_matches(data, item['sha256'])
        digest_matches(data, item['sha1'], 'sha1')

    def verify_existing(candidate):
        if candidate.is_symlink() or not candidate.is_dir() or {p.name for p in candidate.iterdir()} != names:
            raise ValueError(f'Incomplete or invalid immutable originals cache: {candidate}')
        for item in items:
            verify(item, read(candidate / item['input']))

    if directory.exists() or directory.is_symlink():
        verify_existing(directory)
        return directory

    # Reuse a complete older cache offline without touching it. An old partial directory
    # cannot stand in for the new transactional cache, nor prevent a subsequent fresh fetch.
    prefix = 'verified-originals-'
    if directory.name.startswith(prefix):
        previous = directory.with_name('originals-' + directory.name[len(prefix):])
        if previous.exists() and not previous.is_symlink():
            try:
                verify_existing(previous)
            except (ValueError, OSError):
                pass
            else:
                download = lambda item: read(previous / item['input'])

    # A separate retained attempt owns every write, including failures downloading a later file.
    stage = Path(tempfile.mkdtemp(prefix=f'.{directory.name}-fetch-', dir=directory.parent))
    for item in items:
        body = download(item)
        verify(item, body)
        with (stage / item['input']).open('xb') as out:
            out.write(body)
            out.flush()
            os.fsync(out.fileno())
    try:
        stage.rename(directory)
    except OSError as failure:
        if failure.errno not in (errno.EEXIST, errno.ENOTEMPTY):
            raise
        # A concurrently published directory is complete or rejects; never merge into it.
        verify_existing(directory)
    return directory


def publish_fresh_files(destination, entries):
    """Publish only after every declared byte is flushed; leave failed siblings for diagnosis."""
    destination = Path(destination)
    if destination.exists() or destination.is_symlink() or not destination.parent.is_dir():
        raise ValueError('Fresh bundle destination and existing parent required')
    stage = Path(tempfile.mkdtemp(prefix=f'.{destination.name}-write-', dir=destination.parent))
    for name, body in entries:
        with (stage / _basename(name)).open('xb') as stream:
            stream.write(body)
            stream.flush()
            os.fsync(stream.fileno())
    if destination.exists() or destination.is_symlink():
        raise ValueError(f'Refusing to replace bundle destination: {destination}')
    stage.rename(destination)


def _read_regular(path):
    if path.is_symlink() or not path.is_file():
        raise ValueError(f'Missing or symlink bundle input: {path}')
    return path.read_bytes()


def validate_bundle(bundle, expected_spec_sha256, artifact_count):
    if bundle.is_symlink() or not bundle.is_dir():
        raise ValueError(f'Invalid bundle: {bundle}')
    receipt = json.loads(_read_regular(bundle / 'receipt.json'))
    if (receipt.get('spec_sha256') != expected_spec_sha256 or receipt.get('runtime_acceptance') != 'NOT_EVALUATED'
            or receipt.get('publication') != 'NOT_AUTHORIZED_BY_THIS_RECEIPT'):
        raise ValueError('Missing or mismatching bundle provenance')
    expected = {'receipt.json'}
    if artifact_count <= 0 or len(receipt.get('artifacts', [])) != artifact_count:
        raise ValueError('Wrong qualified output population')
    for artifact in receipt['artifacts']:
        name = _basename(artifact['output'])
        if name in expected or not name.endswith('.jar'):
            raise ValueError(f'Invalid or duplicate qualified output: {name}')
        expected.add(name)
        actual = hashlib.sha256(_read_regular(bundle / name)).hexdigest()
        if actual != artifact['output_sha256']:
            raise ValueError(f'Receipt does not match output: {name}')
    if {p.name for p in bundle.iterdir()} != expected:
        raise ValueError(f'Bundle contains undeclared outputs: {bundle}')


def publish_bundle(bundle, destination, expected_spec_sha256, artifact_count):
    """Point at one completed, immutable attempt. Readers must resolve current once per use."""
    bundle, destination = Path(bundle).absolute(), Path(destination).absolute()
    validate_bundle(bundle, expected_spec_sha256, artifact_count)
    if destination.is_symlink():
        raise ValueError(f'Unsafe bundle destination: {destination}')
    destination.mkdir(parents=True, exist_ok=True)
    pointer = destination / 'current'
    if pointer.exists() and not pointer.is_symlink():
        raise ValueError(f'Refusing to replace a non-pointer path: {pointer}')
    temporary = destination / f'.current-{uuid.uuid4()}'
    temporary.symlink_to(os.path.relpath(bundle, destination), target_is_directory=True)
    try:
        os.replace(temporary, pointer)
    finally:
        temporary.unlink(missing_ok=True)
    return pointer


if __name__ == '__main__':
    import argparse
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('bundle', type=Path)
    parser.add_argument('destination', type=Path)
    parser.add_argument('spec_sha256')
    parser.add_argument('artifact_count', type=int)
    args = parser.parse_args()
    print(publish_bundle(args.bundle, args.destination, args.spec_sha256, args.artifact_count))
