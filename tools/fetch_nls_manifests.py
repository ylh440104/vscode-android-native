import gzip
import json
import os
import sys
import urllib.request

commit = "c1c08d4bc39acf595a956a93846b9cd257d466af"
version = "1.150.0"
base = "https://www.vscode-unpkg.net/_lp/" + commit + "/" + version

extensions_dir = sys.argv[1]
output_root = sys.argv[2]
locales = sys.argv[3].split(",")

count = 0
for locale in locales:
    for name in sorted(os.listdir(extensions_dir)):
        package_path = os.path.join(extensions_dir, name, "package.json")
        if not os.path.isfile(package_path):
            continue
        try:
            package = json.load(open(package_path, encoding="utf-8"))
        except Exception:
            continue
        publisher = package.get("publisher")
        extension = package.get("name")
        if not publisher or not extension:
            continue
        extension_id = publisher + "." + extension
        target = os.path.join(output_root, commit, version, locale, extension_id, "package.nls.json")
        if os.path.isfile(target):
            continue
        url = base + "/" + locale + "/" + extension_id + "/package.nls.json"
        try:
            request = urllib.request.Request(url, headers={"Accept-Encoding": "identity", "User-Agent": "vscode-android"})
            with urllib.request.urlopen(request, timeout=20) as response:
                data = response.read()
        except Exception:
            continue
        if data[:2] == bytes([0x1f, 0x8b]):
            try:
                data = gzip.decompress(data)
            except Exception:
                continue
        os.makedirs(os.path.dirname(target), exist_ok=True)
        with open(target, "wb") as handle:
            handle.write(data)
        count += 1

print("downloaded", count, "manifests")
