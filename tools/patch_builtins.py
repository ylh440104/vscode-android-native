import json
import os
import sys

bundle = sys.argv[1]
extensions_dir = sys.argv[2]
prefixes = tuple(sys.argv[3].split(",")) if len(sys.argv) > 3 else ("android-",)

entries = []
if os.path.isdir(extensions_dir):
    for name in sorted(os.listdir(extensions_dir)):
        if not name.startswith(prefixes):
            continue
        manifest = os.path.join(extensions_dir, name, "package.json")
        if not os.path.isfile(manifest):
            continue
        try:
            package_json = json.load(open(manifest, encoding="utf-8"))
        except Exception:
            continue
        entries.append({"packageJSON": package_json, "extensionPath": name})

if not entries:
    print("no builtin entries to inject")
    raise SystemExit(0)

payload = ",".join(json.dumps(entry, ensure_ascii=False, separators=(",", ":")) for entry in entries)
data = open(bundle, encoding="utf-8", errors="ignore").read()
needle = 'c=[{extensionPath:"bat"'
if needle not in data:
    print("builtin list marker not found")
    raise SystemExit(1)
data = data.replace(needle, "c=[" + payload + ",{extensionPath:\"bat\"", 1)
open(bundle, "w", encoding="utf-8").write(data)
print("injected", len(entries), "builtin extensions")
