import json
import sys

path = sys.argv[1] if len(sys.argv) > 1 else "app/src/main/assets/vscode-official/product.json"
data = json.load(open(path, encoding="utf-8"))
base = "https://appassets.androidplatform.net/assets/vscode-official"
data["webviewContentExternalBaseUrlTemplate"] = base + "/out/vs/workbench/contrib/webview/browser/pre/"
data["enableTelemetry"] = False
data["enableExperiments"] = False
gallery = data.setdefault("extensionsGallery", {})
gallery["nlsBaseUrl"] = base + "/nls-packs/"
gallery["serviceUrl"] = "http://127.0.0.1:8123/native/gallery"
gallery["itemUrl"] = "https://open-vsx.org/extension/{publisher}/{name}"
gallery["publisherUrl"] = "https://open-vsx.org/publisher/{publisher}"
gallery["resourceUrlTemplate"] = "http://127.0.0.1:8123/native/unpkg/{publisher}/{name}/{version}/{path}"
proposals = data.get("extensionEnabledApiProposals") or {}
proposals["local.android-fs"] = ["textSearchProvider"]
data["extensionEnabledApiProposals"] = proposals
json.dump(data, open(path, "w", encoding="utf-8"), ensure_ascii=False)
print("patched product.json", data["webviewContentExternalBaseUrlTemplate"])
