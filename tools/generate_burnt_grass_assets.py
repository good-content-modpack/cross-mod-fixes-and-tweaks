#!/usr/bin/env python3
import argparse
import json
import os
import re
import shutil
import subprocess
import sys
import tempfile
import zipfile
from pathlib import Path


MOD_ROOT = Path(__file__).resolve().parent.parent
RESOURCE_PATH = MOD_ROOT / "src/main/resources/data/cross_mod_fixes/burnt_grass_replacements.json"
ASSETS_ROOT = MOD_ROOT / "src/main/resources/assets/cross_mod_fixes"
DATA_ROOT = MOD_ROOT / "src/main/resources/data/cross_mod_fixes"
MOD_CACHE = Path.home() / ".cache/bc/packwiz-downloads/mods"


def parse_id(value: str, default_namespace: str | None = None) -> tuple[str, str]:
    if not isinstance(value, str):
        raise ValueError(f"Expected a resource ID, got {value!r}")
    namespace, path = value.split(":", 1) if ":" in value else (default_namespace, value)
    if (not namespace or not re.fullmatch(r"[a-z0-9_.-]+", namespace) or
            not re.fullmatch(r"[a-z0-9_./-]+", path) or any(part in ('', '.', '..') for part in path.split('/'))):
        raise ValueError(f"Invalid resource ID: {value!r}")
    return namespace, path


def load_entries(path=RESOURCE_PATH):
    if not path.is_file():
        raise ValueError(f"Missing burnt-grass mapping: {path}; supply --manifest with the authored mapping")
    data = json.loads(path.read_text(encoding="utf-8"))
    if not isinstance(data, dict) or not isinstance(data.get("values"), list) or not data["values"]:
        raise ValueError(f"Expected a nonempty values list in {path}")
    entries = data["values"]
    for entry in entries:
        if not isinstance(entry, dict) or "source" not in entry:
            raise ValueError(f"Expected an object with a source resource ID: {entry!r}")
        parse_id(entry["source"])
        if "target" in entry:
            parse_id(entry["target"])
    targets(entries)
    return entries


def discover_mod_jars(cache=MOD_CACHE) -> dict[str, list[Path]]:
    if not cache.is_dir():
        raise ValueError(f"Missing local mod cache: {cache}; supply --mod-cache")
    mapping = {}
    for jar_path in sorted(cache.glob("*.jar")):
        with zipfile.ZipFile(jar_path) as jar:
            for entry in jar.infolist():
                if entry.filename.startswith("assets/") and not entry.is_dir():
                    mapping.setdefault(entry.filename, []).append(jar_path)
    return mapping


JARS = {}


class MissingAsset(ValueError):
    pass


def read_asset(asset_path):
    providers = JARS.get(asset_path, [])
    if not providers:
        raise MissingAsset(f"Missing asset: {asset_path}")
    if len(providers) != 1:
        raise ValueError(f"Ambiguous asset {asset_path}: {providers}")
    with zipfile.ZipFile(providers[0]) as jar:
        return jar.read(asset_path)


def first_model_reference(blockstate: dict) -> str:
    if "variants" in blockstate:
        for value in blockstate["variants"].values():
            if isinstance(value, list):
                return value[0]["model"]
            return value["model"]
    if "multipart" in blockstate:
        for part in blockstate["multipart"]:
            apply = part["apply"]
            if isinstance(apply, list):
                return apply[0]["model"]
            return apply["model"]
    raise ValueError(f"Unsupported blockstate format: {blockstate}")


def read_asset_text(namespace: str, asset_type: str, relative_path: str) -> dict:
    asset_path = f"assets/{namespace}/{asset_type}/{relative_path}.json"
    data = json.loads(read_asset(asset_path).decode('utf-8'))
    if not isinstance(data, dict):
        raise ValueError(f"Expected asset object: {asset_path}")
    return data


def model_slots(model_ref: str, current_namespace: str, chain=()) -> dict:
    namespace, path = parse_id(model_ref, current_namespace)
    key = f"{namespace}:{path}"
    if key in chain or len(chain) >= 64:
        raise ValueError(f"Cyclic or too deep model parent chain: {' -> '.join((*chain, key))}")
    model = read_asset_text(namespace, "models", path)
    parent = model.get("parent")
    if parent:
        try:
            slots = model_slots(parent, namespace, (*chain, key))
        except MissingAsset:
            if parse_id(parent, namespace)[0] != 'minecraft':
                raise
            slots = {}  # The base game archive need not be installed in the mod cache.
    else:
        slots = {}
    textures = model.get('textures', {})
    if not isinstance(textures, dict) or not all(isinstance(v, str) and v for v in textures.values()):
        raise ValueError(f"Invalid texture slots in model {key}")
    slots.update({slot: (value, namespace) for slot, value in textures.items()})
    return slots


def resolve_model_textures(model_ref: str, current_namespace: str) -> dict:
    slots = model_slots(model_ref, current_namespace)
    return {slot: resolve_texture_reference(slot, slots) for slot in slots}


def resolve_texture_reference(slot: str, textures: dict) -> str:
    visited = []
    while True:
        if slot in visited:
            raise ValueError(f"Cyclic texture alias: {' -> '.join((*visited, slot))}")
        if slot not in textures:
            raise ValueError(f"Unresolved model texture alias #{slot} from {' -> '.join(visited)}")
        visited.append(slot)
        value, namespace = textures[slot]
        if not value.startswith('#'):
            return ':'.join(parse_id(value, namespace))
        slot = value[1:]


def resolve_source_textures(source_id: str) -> tuple[str | None, str | None]:
    namespace, path = parse_id(source_id)
    try:
        blockstate = read_asset_text(namespace, "blockstates", path)
        model_ref = first_model_reference(blockstate)
        textures = resolve_model_textures(model_ref, namespace)
    except MissingAsset as missing:
        print(f"{source_id}: {missing}; using burnt fallback textures", file=sys.stderr)
        return None, None
    side = textures.get("side") or textures.get("north") or textures.get("all")
    bottom = textures.get("bottom") or textures.get("down") or textures.get("all") or side
    if side is None:
        raise ValueError(f"Model for {source_id} has no side, north, or all texture slot")
    return side, bottom


def extract_texture(
    texture_ref: str | None,
    fallback_ref: str,
    destination: Path,
    burntify: bool,
    crest_overlay_path: Path | None = None,
    classes: Path | None = None,
):
    def texture(reference):
        namespace, path = parse_id(reference)
        return read_asset(f"assets/{namespace}/textures/{path}.png")

    requested = texture_ref or fallback_ref
    try:
        data = texture(requested)
    except MissingAsset as missing:
        if requested == fallback_ref:
            raise
        print(f"{destination.name}: {missing}; using {fallback_ref}", file=sys.stderr)
        data = texture(fallback_ref)
    destination.parent.mkdir(parents=True, exist_ok=True)
    destination.write_bytes(data)
    if burntify:
        command = ["java", "-cp", str(classes), "BurntifyPng", str(destination), str(destination)]
        if crest_overlay_path is not None:
            command.append(str(crest_overlay_path))
        subprocess.run(
            command,
            check=True,
            cwd=MOD_ROOT,
        )


def write_json(path: Path, payload: dict):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(payload, indent=2) + "\n")


def targets(entries):
    result = {}
    for entry in entries:
        if entry.get("target", "").startswith("burnt:"):
            continue
        source_id = entry["source"]
        _, path = parse_id(source_id)
        if not re.fullmatch(r"[a-z0-9_-]+", path):
            raise ValueError(f"Unsupported burnt-grass source path: {source_id}")
        name = f"burnt_{path}"
        if name in result:
            raise ValueError(f"Duplicate generated output: {name}")
        result[name] = source_id
    return result


def generate(staging, entries, assets, data):
    mapped = targets(entries)
    if not mapped:
        return
    classes = staging / "classes"
    classes.mkdir()
    subprocess.run(["javac", "-d", str(classes), str(MOD_ROOT / "tools/BurntifyPng.java")], check=True, cwd=MOD_ROOT)
    crest_overlay_path = staging / "crest.png"
    extract_texture("burnt:block/burnt_grass", "burnt:block/burnt_grass", crest_overlay_path, burntify=False)
    outputs = []
    for target_path, source_id in mapped.items():
        side_ref, bottom_ref = resolve_source_textures(source_id)
        owned_paths = [(assets, f"blockstates/{target_path}.json"),
                       (assets, f"models/block/{target_path}.json"),
                       (assets, f"models/item/{target_path}.json"),
                       (data, f"loot_tables/blocks/{target_path}.json"),
                       (assets, f"textures/block/{target_path}_side.png"),
                       (assets, f"textures/block/{target_path}_bottom.png")]
        generated = [staging / ("assets" if root == assets else "data") / name for root, name in owned_paths]
        outputs.extend((written, root, Path(name)) for written, (root, name) in zip(generated, owned_paths))
        blockstate_path, block_model_path, item_model_path, loot_path, side_texture_path, bottom_texture_path = generated

        write_json(blockstate_path, {"variants": {"": {"model": f"cross_mod_fixes:block/{target_path}"}}})
        write_json(
            block_model_path,
            {
                "parent": "block/cube",
                "textures": {
                    "down": f"cross_mod_fixes:block/{target_path}_bottom",
                    "up": "burnt:block/burnt_grass",
                    "north": f"cross_mod_fixes:block/{target_path}_side",
                    "east": f"cross_mod_fixes:block/{target_path}_side",
                    "south": f"cross_mod_fixes:block/{target_path}_side",
                    "west": f"cross_mod_fixes:block/{target_path}_side",
                    "particle": f"cross_mod_fixes:block/{target_path}_bottom",
                },
                "render_type": "solid",
            },
        )
        write_json(item_model_path, {"parent": f"cross_mod_fixes:block/{target_path}"})
        write_json(
            loot_path,
            {
                "type": "minecraft:block",
                "pools": [
                    {
                        "rolls": 1,
                        "entries": [{"type": "minecraft:item", "name": f"cross_mod_fixes:{target_path}"}],
                        "conditions": [{"condition": "minecraft:survives_explosion"}],
                    }
                ],
            },
        )

        extract_texture(
            side_ref,
            "burnt:block/burnt_grass_side",
            side_texture_path,
            burntify=True,
            crest_overlay_path=crest_overlay_path,
            classes=classes,
        )
        extract_texture(bottom_ref, "burnt:block/burnt_dirt", bottom_texture_path, burntify=True, classes=classes)

    # Preflight every inventoried file before touching source. Old/unrelated files
    # are not owned by this run, so leave them alone rather than guessing ownership.
    for written, root, name in outputs:
        destination = root / name
        if (not written.is_file() or written.stat().st_size == 0 or destination != destination.resolve()
                or (destination.exists() and not destination.is_file())):
            raise ValueError(f"Invalid generated resource or destination: {destination}")
    for written, root, name in outputs:
        destination = root / name
        destination.parent.mkdir(parents=True, exist_ok=True)
        with tempfile.NamedTemporaryFile(dir=destination.parent, delete=False) as output:
            temporary = Path(output.name)
        try:
            shutil.copyfile(written, temporary)
            temporary.chmod(destination.stat().st_mode & 0o777 if destination.exists() else 0o644)
            os.replace(temporary, destination)
        finally:
            temporary.unlink(missing_ok=True)


def main():
    parser = argparse.ArgumentParser(description='Generate assets for an authored, reviewed burnt-grass replacement mapping.')
    parser.add_argument('--manifest', type=Path, default=RESOURCE_PATH)
    parser.add_argument('--mod-cache', type=Path, default=MOD_CACHE)
    args = parser.parse_args()
    entries = load_entries(args.manifest)
    JARS.clear()
    JARS.update(discover_mod_jars(args.mod_cache))
    with tempfile.TemporaryDirectory(prefix="burnt-grass-") as tree:
        generate(Path(tree), entries, ASSETS_ROOT, DATA_ROOT)


if __name__ == "__main__":
    main()
