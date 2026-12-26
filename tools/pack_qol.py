"""Make a client or dedicated-server overlay using the pinned 1.21.1 mods."""
import argparse
from concurrent.futures import ThreadPoolExecutor
import hashlib
import io
import json
from pathlib import Path
import re
import time
import urllib.request
import zipfile

ROOT = Path(__file__).resolve().parents[1]
LOCK = ROOT / "tools/qol-mods.json"
USER_AGENT = "Arrogant-Craft/1.1 (https://github.com/leziren12356/Arrogant-Craft)"
TRANSLATED = ("colorfulhearts", "extremesoundmuffler")


def verify(mod, data):
    if hashlib.sha512(data).hexdigest() != mod["sha512"]:
        raise ValueError(f"SHA-512 mismatch for {mod['file']}")
    with zipfile.ZipFile(io.BytesIO(data)) as jar:
        if jar.testzip() or "META-INF/neoforge.mods.toml" not in jar.namelist():
            raise ValueError(f"Invalid NeoForge JAR: {mod['file']}")
        if mod["id"] in TRANSLATED:
            folder = f"assets/{mod['id']}/lang"
            english = json.loads(jar.read(folder + "/en_us.json"))
            chinese = json.loads((ROOT / "pack/kubejs" / folder / "zh_cn.json").read_text("utf-8"))
            if english.keys() != chinese.keys():
                raise ValueError(f"Language keys differ: {mod['id']}")
            for key, value in english.items():
                if not chinese[key] or re.findall(r"%[sd]", value) != re.findall(r"%[sd]", chinese[key]):
                    raise ValueError(f"Check translation for {key}")
    return data


def read_mod(mod, local):
    if local:
        return verify(mod, (local / mod["file"]).read_bytes())
    errors = []
    for attempt in range(3):
        if attempt:
            time.sleep(attempt)
        for url in mod["urls"]:
            try:
                request = urllib.request.Request(url, headers={"User-Agent": USER_AGENT})
                with urllib.request.urlopen(request, timeout=30) as response:
                    data = response.read()
                return verify(mod, data)
            except (OSError, ValueError) as exc:
                errors.append(str(exc))
    raise RuntimeError(f"Cannot obtain {mod['file']} from {mod['page']}: {errors[-1]}")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("output", type=Path, help="New ZIP file")
    parser.add_argument("--server", action="store_true", help="Include only shared mods")
    parser.add_argument("--local", type=Path, help="Read JARs from this folder instead of downloading")
    args = parser.parse_args()
    if args.output.suffix.lower() != ".zip" or args.output.exists():
        parser.error("Provide a new .zip destination")

    mods = json.loads(LOCK.read_text("utf-8"))
    for key in ("id", "file"):
        if len({m[key] for m in mods}) != len(mods):
            raise ValueError("Duplicate " + key)
    for mod in mods:
        if mod["side"] not in ("client", "both") or not re.fullmatch(r"[A-Za-z0-9_.+\-]+\.jar", mod["file"]):
            raise ValueError(mod["id"])
    if args.server:
        mods = [m for m in mods if m["side"] == "both"]

    with ThreadPoolExecutor(max_workers=4) as pool:
        content = dict(zip(("mods/" + m["file"] for m in mods),
                           pool.map(lambda m: read_mod(m, args.local), mods)))
    if not args.server:
        for key in TRANSLATED:
            path = f"kubejs/assets/{key}/lang/zh_cn.json"
            content[path] = (ROOT / "pack" / path).read_bytes()

    # Reproducible ZIP, with no instance configs, saves or launcher metadata.
    with zipfile.ZipFile(args.output, "x") as out:
        for path, data in sorted(content.items()):
            out.writestr(zipfile.ZipInfo(path), data, compress_type=zipfile.ZIP_STORED)
    with zipfile.ZipFile(args.output) as out:
        if set(out.namelist()) != set(content) or any(out.read(k) != v for k, v in content.items()):
            raise ValueError("Archive verification failed")
    print("Verified", len(mods), "mods in", args.output, hashlib.sha256(args.output.read_bytes()).hexdigest())


if __name__ == "__main__":
    main()
