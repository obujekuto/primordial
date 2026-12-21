"""Embeds the mod's config schemas into index.html, so the editor works before any server has run.

    python tools/config-editor/bundle.py [schema folder]

The folder defaults to the one the game tests write (build/run/gameTest/config/primordial/schema): run
./gradlew build first, so the schemas match the code.
"""
import json
import pathlib
import re
import sys

ROOT = pathlib.Path(__file__).resolve().parents[2]
folder = pathlib.Path(sys.argv[1]) if len(sys.argv) > 1 else ROOT / "build/run/gameTest/config/primordial/schema"
schemas = {path.name.removesuffix(".schema.json"): json.loads(path.read_text(encoding="utf-8"))
           for path in sorted(folder.glob("*.schema.json"))}
if not schemas:
    sys.exit(f"No schemas in {folder}")
page = ROOT / "tools/config-editor/index.html"
text = page.read_text(encoding="utf-8")
embedded = json.dumps(schemas, ensure_ascii=False, separators=(",", ":")).replace("</", "<\\/")
text, count = re.subn(r'(<script id="schemas" type="application/json">).*?(</script>)',
                      lambda m: m.group(1) + embedded + m.group(2), text, flags=re.S)
assert count == 1
page.write_text(text, encoding="utf-8")
print(f"Embedded {len(schemas)} schemas")
