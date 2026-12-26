"""Build the loot-stage overlay from tracked files and a verified upstream LootJS JAR."""
import argparse
import hashlib
import re
import time
import urllib.error
import urllib.request
import zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
PACK = ROOT / "pack"
SCRIPT = "kubejs/server_scripts/ac_loot_stages.js"
QUEST = "config/ftbquests/quests/chapters/ac_loot.snbt"
JAR = "lootjs-neoforge-1.21.1-3.7.0.jar"
URL = "https://cdn.modrinth.com/data/fJFETWDN/versions/5AZDyUSn/" + JAR
SHA512 = (
    "fab507e70197e74ffba43bd400066f55ef58c2f91cb213efedf4acd2a2ad7876"
    "d9de905f02788a0b6831304c2177fdc9996c435bcf855eabdb4daca7581270bc"
)


def verify_files():
    script = (PACK / SCRIPT).read_text("utf-8")
    chapter = (PACK / QUEST).read_text("utf-8")
    if sorted(re.findall(r'command: "/acstage grant (\d)"', chapter)) != ["2", "2", "3", "3"]:
        raise ValueError("Expected one quest reward per branch and unlock")
    if 'click_action: "run_command:/acstage status"' not in chapter:
        raise ValueError("Missing stage status button")
    ids = []
    for path in (PACK / QUEST).parent.glob("*.snbt"):
        ids.extend(re.findall(r'\bid:\s*"([0-9A-Fa-f]{16})"', path.read_text("utf-8")))
    if len(set(ids)) != len(ids):
        raise ValueError("Duplicate FTB Quests object ID")
    for key in ("ac_stage_1", "ac_stage_2", "ac_stage_3", "LootType.CHEST", "LootType.ENTITY"):
        if key not in script:
            raise ValueError("Missing stage or loot type " + key)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("output", type=Path, help="Destination .zip file")
    parser.add_argument("--jar", type=Path, help="Use a local copy of the pinned LootJS release")
    args = parser.parse_args()
    verify_files()
    if args.output.suffix.lower() != ".zip":
        parser.error("Choose a .zip destination")
    if args.jar:
        data = args.jar.read_bytes()
    else:
        request = urllib.request.Request(URL, headers={
            "User-Agent": "Arrogant-Craft/1.0 (https://github.com/leziren12356/Arrogant-Craft)"
        })
        for attempt in range(3):
            try:
                with urllib.request.urlopen(request, timeout=30) as response:
                    data = response.read()
                break
            except (urllib.error.URLError, TimeoutError) as exc:
                if attempt == 2:
                    parser.error(f"Could not fetch LootJS ({exc}). Supply --jar {JAR} to build offline.")
                time.sleep(attempt + 1)
    if hashlib.sha512(data).hexdigest() != SHA512:
        raise ValueError("LootJS SHA-512 mismatch")
    files = {script: (PACK / script).read_bytes() for script in (SCRIPT, QUEST)}
    files["mods/" + JAR] = data
    with zipfile.ZipFile(args.output, "x", compression=zipfile.ZIP_DEFLATED) as out:
        for path, raw in files.items():
            out.writestr(path, raw)
    with zipfile.ZipFile(args.output) as out:
        if set(out.namelist()) != set(files) or any(out.read(k) != v for k, v in files.items()):
            raise ValueError("Archive verification failed")
    print("OK", args.output, hashlib.sha256(args.output.read_bytes()).hexdigest())


if __name__ == "__main__":
    main()
