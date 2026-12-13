import gzip
import json
import os
import sys
import urllib.request

commit = "c1c08d4bc39acf595a956a93846b9cd257d466af"
base = "https://main.vscode-cdn.net/stable/" + commit
root = sys.argv[1] if len(sys.argv) > 1 else "app/src/main/assets/vscode-official/extensions"


def _is_gzip(path):
    try:
        with open(path, "rb") as handle:
            return handle.read(2) == b"\x1f\x8b"
    except Exception:
        return False

fetched = 0
for name in sorted(os.listdir(root)):
    package_path = os.path.join(root, name, "package.json")
    if not os.path.isfile(package_path):
        continue
    try:
        package = json.load(open(package_path, encoding="utf-8"))
    except Exception:
        continue
    browser = package.get("browser")
    if not browser:
        continue
    relative = browser[2:] if browser.startswith("./") else browser
    candidates = [relative, relative + ".js"]
    if any(os.path.isfile(os.path.join(root, name, candidate)) and not _is_gzip(os.path.join(root, name, candidate)) for candidate in candidates):
        continue
    for candidate in candidates:
        url = base + "/extensions/" + name + "/" + candidate
        try:
            request = urllib.request.Request(url, headers={"Accept-Encoding": "identity", "User-Agent": "vscode-android"})
            with urllib.request.urlopen(request, timeout=30) as response:
                data = response.read()
        except Exception:
            continue
        if data[:2] == b"\x1f\x8b":
            try:
                data = gzip.decompress(data)
            except Exception:
                continue
        if not data:
            continue
        target = os.path.join(root, name, candidate)
        os.makedirs(os.path.dirname(target), exist_ok=True)
        with open(target, "wb") as handle:
            handle.write(data)
        print("fetched", name, candidate, len(data))
        fetched += 1
        break

print("total fetched", fetched)
