#!/usr/bin/env python3
import json
import os
import re
import shutil
import subprocess
import tempfile
import zipfile
from pathlib import Path


MOD_ROOT = Path(__file__).resolve().parent.parent
WORKSPACE_ROOT = MOD_ROOT.parent.parent.parent
RESOURCE_PATH = MOD_ROOT / "src/main/resources/data/cross_mod_fixes/burnt_grass_replacements.json"
ASSETS_ROOT = MOD_ROOT / "src/main/resources/assets/cross_mod_fixes"
DATA_ROOT = MOD_ROOT / "src/main/resources/data/cross_mod_fixes"
MOD_CACHE = WORKSPACE_ROOT / "generated/cache/packwiz-downloads/mods"


def parse_id(value: str, default_namespace: str | None = None) -> tuple[str, str]:
    if ":" in value:
        namespace, path = value.split(":", 1)
        return namespace, path
    if default_namespace is None:
        raise ValueError(f"Missing namespace for {value}")
    return default_namespace, value


def load_entries():
    data = json.loads(RESOURCE_PATH.read_text())
    return data["values"]


def discover_mod_jars() -> dict[str, Path]:
    mapping = {}
    for jar_path in sorted(MOD_CACHE.glob("*.jar")):
        with zipfile.ZipFile(jar_path) as jar:
            for name in jar.namelist():
                if not name.startswith("assets/"):
                    continue
                parts = name.split("/")
                if len(parts) < 3:
                    continue
                mapping.setdefault(parts[1], jar_path)
    return mapping


JARS = {}


def load_json_from_jar(jar_path: Path, asset_path: str):
    with zipfile.ZipFile(jar_path) as jar:
        with jar.open(asset_path) as handle:
            return json.loads(handle.read().decode("utf-8"))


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
    jar_path = JARS[namespace]
    return load_json_from_jar(jar_path, f"assets/{namespace}/{asset_type}/{relative_path}.json")


def resolve_model_textures(model_ref: str, current_namespace: str) -> dict:
    namespace, path = parse_id(model_ref, current_namespace)
    model = read_asset_text(namespace, "models", path)
    textures = {}
    parent = model.get("parent")
    if parent:
        textures.update(resolve_model_textures(parent, namespace))
    textures.update(model.get("textures", {}))
    resolved = {}
    for key, value in textures.items():
        resolved[key] = resolve_texture_reference(value, textures, namespace)
    return resolved


def resolve_texture_reference(value: str, textures: dict, namespace: str) -> str:
    while value.startswith("#"):
        value = textures[value[1:]]
    resolved_namespace, resolved_path = parse_id(value, namespace)
    return f"{resolved_namespace}:{resolved_path}"


def resolve_source_textures(source_id: str) -> tuple[str | None, str | None]:
    namespace, path = parse_id(source_id)
    try:
        blockstate = read_asset_text(namespace, "blockstates", path)
        model_ref = first_model_reference(blockstate)
        textures = resolve_model_textures(model_ref, namespace)
    except Exception:
        textures = {}
    side = textures.get("side") or textures.get("north") or textures.get("all")
    bottom = textures.get("bottom") or textures.get("down") or textures.get("all") or side
    return side, bottom


def extract_texture(
    texture_ref: str | None,
    fallback_ref: str,
    destination: Path,
    burntify: bool,
    crest_overlay_path: Path | None = None,
    classes: Path | None = None,
):
    texture_ref = texture_ref or fallback_ref
    namespace, path = parse_id(texture_ref)
    if namespace == "minecraft":
        namespace, path = parse_id(fallback_ref)
    jar_path = JARS[namespace]
    asset_path = f"assets/{namespace}/textures/{path}.png"
    with zipfile.ZipFile(jar_path) as jar:
        try:
            data = jar.read(asset_path)
        except KeyError:
            fallback_ns, fallback_path = parse_id(fallback_ref)
            with zipfile.ZipFile(JARS[fallback_ns]) as fallback_jar:
                data = fallback_jar.read(f"assets/{fallback_ns}/textures/{fallback_path}.png")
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
    entries = load_entries()
    JARS.update(discover_mod_jars())
    with tempfile.TemporaryDirectory(prefix="burnt-grass-") as tree:
        generate(Path(tree), entries, ASSETS_ROOT, DATA_ROOT)


if __name__ == "__main__":
    main()
