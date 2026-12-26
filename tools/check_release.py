"""Check the installable overlay using Python 3.10+ and no Minecraft dependencies."""
from pathlib import Path
import hashlib
import json
import re
import zipfile

ROOT = Path(__file__).resolve().parents[1]
PACK = ROOT / "pack"
RES = ROOT / "mod/src/main/resources"
ITEMS = {
    "casual": {"dawn_alloy", "spring_crystal", "dawn_ring", "spring_ring"},
    "expert": {"singularity_alloy", "chaos_crystal", "singularity_ring", "chaos_ring"},
}


def require(ok, detail):
    if not ok:
        raise ValueError(detail)


def recipes(jar, name):
    prefix = f"mode_packs/{name}/"
    require(json.loads(jar.read(prefix + "pack.mcmeta"))["pack"]["pack_format"] == 48, name)
    prefix += "data/"
    data = {}
    for path in jar.namelist():
        if not path.startswith(prefix) or not path.endswith(".json"):
            continue
        namespace, slug = path[len(prefix):].removesuffix(".json").split("/recipe/")
        obj = json.loads(jar.read(path))
        pattern = obj["pattern"]
        require(1 <= len(pattern) <= 3 and 1 <= len(pattern[0]) <= 3, path)
        require(all(len(row) == len(pattern[0]) for row in pattern), path)
        require(set("".join(pattern)) - {" "} == set(obj["key"]), path)
        require(1 <= obj["result"].get("count", 1) <= 64, path)
        data[f"{namespace}:{slug}"] = obj
    return data


def check_modes(jar):
    targets = {}
    for name, items in ITEMS.items():
        base = recipes(jar, name)
        tech = recipes(jar, name + "_tech")
        effective = base | tech
        require(len(base) == 14 and len(effective) == 50, f"Unexpected recipe count in {name}")
        exclusive = {"arrogant_modes:" + key for key in items}
        require({k for k in effective if k.startswith("arrogant_modes:")} == exclusive, name)
        require(all(effective[k]["result"]["id"] == k for k in exclusive), name)
        for key, recipe in effective.items():
            for part in recipe["key"].values():
                ingredient = part.get("item", "")
                if ingredient.startswith("arrogant_modes:"):
                    require(ingredient in exclusive, f"{name} {key} uses {ingredient}")
        targets[name] = {key: obj["result"]["id"] for key, obj in effective.items() if key not in exclusive}
    require(targets["casual"] == targets["expert"], "The two modes override different targets")

    all_items = set.union(*ITEMS.values())
    rings = json.loads(jar.read("data/curios/tags/item/ring.json"))["values"]
    require(set(rings) == {"arrogant_modes:" + k for k in all_items if k.endswith("_ring")}, rings)
    for language in ("zh_cn", "en_us"):
        texts = json.loads(jar.read(f"assets/arrogant_modes/lang/{language}.json"))
        for item in all_items:
            key = "item.arrogant_modes." + item
            require(texts.get(key) and texts.get(key + ".description"), f"{language} {key}")
            model = json.loads(jar.read(f"assets/arrogant_modes/models/item/{item}.json"))
            ns, path = model["textures"]["layer0"].split(":")
            require(jar.read(f"assets/{ns}/textures/{path}.png").startswith(b"\x89PNG"), item)


def main():
    jars = list((PACK / "mods").glob("*.jar"))
    require(len(jars) == 1 and jars[0].name.startswith("arrogant-modes-"), jars)
    release = jars[0]
    build = ROOT / "mod/build/libs" / release.name
    if build.exists():
        require(release.read_bytes() == build.read_bytes(), "Re-copy the latest build to pack/mods/")
    with zipfile.ZipFile(release) as jar:
        require(jar.testzip() is None, "Broken archive")
        for src in RES.rglob("*"):
            if src.is_file():
                raw = jar.read(src.relative_to(RES).as_posix())
                expected = src.read_bytes()
                if src.suffix != ".png":
                    raw, expected = (v.replace(b"\r\n", b"\n") for v in (raw, expected))
                require(raw == expected, f"Outdated resource {src}")
        for key in ("ArrogantModes", "ModeMenu", "ModeSync", "ModeItems", "combat/ModeCombat"):
            entry = jar.read("dev/arrogant/modes/" + key + ".class")
            require(int.from_bytes(entry[6:8], "big") == 65, f"Expected Java 21 bytecode for {key}")
        check_modes(jar)
    chapter = (PACK / "config/ftbquests/quests/chapters/ac_mode.snbt").read_text("utf-8")
    actions = re.findall(r'click_action:\s*"([^"]+)"', chapter)
    require(sorted(actions) == ["run_command:/acmode " + x for x in ("casual", "classic", "expert", "status")], actions)
    print("PASS: Java 21, packaged resources, 50 recipes per mode, 8 items, 4 commands")
    print(hashlib.sha256(release.read_bytes()).hexdigest(), release.name)


if __name__ == "__main__":
    main()
