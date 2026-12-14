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

EXTRA_IDS = [
    "vscode.github-authentication",
    "vscode.github",
    "vscode.microsoft-authentication",
    "vscode.copilot",
    "vscode.copilot-chat",
]

extensions = []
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
    if publisher and extension:
        extensions.append(publisher + "." + extension)

downloaded = 0
stubbed = 0
for locale in locales:
    for extension_id in extensions:
        target = os.path.join(output_root, commit, version, locale, extension_id, "package.nls.json")
        if os.path.isfile(target):
            continue
        data = None
        url = base + "/" + locale + "/" + extension_id + "/package.nls.json"
        try:
            request = urllib.request.Request(url, headers={"Accept-Encoding": "identity", "User-Agent": "vscode-android"})
            with urllib.request.urlopen(request, timeout=20) as response:
                data = response.read()
        except Exception:
            data = None
        if data:
            if data[:2] == bytes([0x1f, 0x8b]):
                try:
                    data = gzip.decompress(data)
                except Exception:
                    data = None
        if data:
            downloaded += 1
        else:
            data = b"{}"
            stubbed += 1
        os.makedirs(os.path.dirname(target), exist_ok=True)
        with open(target, "wb") as handle:
            handle.write(data)
        alias = os.path.join(os.path.dirname(target), "package")
        with open(alias, "wb") as handle:
            handle.write(data)

for locale in locales:
    for extension_id in EXTRA_IDS:
        target = os.path.join(output_root, commit, version, locale, extension_id, "package.nls.json")
        if os.path.isfile(target):
            continue
        alias_dir = os.path.join(output_root, commit, version, locale, extension_id)
        os.makedirs(alias_dir, exist_ok=True)
        for filename in ("package.nls.json", "package"):
            with open(os.path.join(alias_dir, filename), "wb") as handle:
                handle.write(b"{}")
        stubbed += 1

print("extensions", len(extensions), "downloaded", downloaded, "stubbed", stubbed)