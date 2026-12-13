import json
import os

commit = "c1c08d4bc39acf595a956a93846b9cd257d466af"
base = "https://appassets.androidplatform.net/assets/vscode-official"

product = {
    "nameShort": "Code",
    "nameLong": "Code",
    "applicationName": "code",
    "dataFolderName": ".vscode",
    "version": "1.150.0",
    "commit": commit,
    "quality": "stable",
    "enableTelemetry": False,
    "builtInExtensions": [],
    "configurationDefaults": {
        "workbench.colorTheme": "Dark Modern",
        "telemetry.telemetryLevel": "off",
        "update.mode": "none",
        "extensions.autoUpdate": False,
        "extensions.autoCheckUpdates": False,
        "workbench.startupEditor": "none",
        "workbench.tips.enabled": False,
        "window.autoDetectColorScheme": False,
        "workbench.welcomePage.walkthroughs.openOnInstall": False
    },
    "additionalBuiltinExtensions": [],
    "webEndpointUrl": base,
    "webEndpointUrlTemplate": base,
    "webviewContentExternalBaseUrlTemplate": base + "/out/vs/workbench/contrib/webview/browser/pre/",
    "extensionsGallery": {
        "serviceUrl": "http://127.0.0.1:8123/native/gallery",
        "itemUrl": "https://open-vsx.org/extension/{publisher}/{name}",
        "publisherUrl": "https://open-vsx.org/publisher/{publisher}",
        "resourceUrlTemplate": "http://127.0.0.1:8123/native/unpkg/{publisher}/{name}/{version}/{path}"
    }
}

extensions = []
directory = "app/src/main/assets/vscode-ext"
if os.path.isdir(directory):
    for name in sorted(os.listdir(directory)):
        if os.path.isdir(os.path.join(directory, name)):
            extensions.append(name)

additional = ["https://appassets.androidplatform.net/assets/vscode-ext/" + name for name in ["android-fs", "android-term", "android-git", "android-lsp", "android-ext"]]
builtin_dir = "app/src/main/assets/vscode-builtin"
if os.path.isdir(builtin_dir):
    for name in sorted(os.listdir(builtin_dir)):
        if os.path.isdir(os.path.join(builtin_dir, name)):
            additional.append("https://appassets.androidplatform.net/assets/vscode-builtin/" + name)


builtins = []
extensions_dir = "app/src/main/assets/vscode-official/extensions"
if os.path.isdir(extensions_dir):
    for name in sorted(os.listdir(extensions_dir)):
        pkg = os.path.join(extensions_dir, name, "package.json")
        if not os.path.isfile(pkg):
            continue
        try:
            data = json.load(open(pkg, encoding="utf-8"))
        except Exception:
            continue
        builtins.append({"packageJSON": data, "extensionPath": name})

builtin_json = json.dumps(builtins, ensure_ascii=False)


html = """<!DOCTYPE html>
<html lang="zh">
<head>
<meta charset="utf-8" />
<meta name="color-scheme" content="dark" />
<meta name="mobile-web-app-capable" content="yes" />
<meta name="apple-mobile-web-app-capable" content="yes" />
<meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, minimum-scale=1.0, user-scalable=no" />
<link rel="stylesheet" href="out/vs/workbench/workbench.web.main.internal.css" />
<meta id="vscode-workbench-builtin-extensions" data-settings="BUILTIN_JSON" />
<style>
  html, body { height: 100%; margin: 0; padding: 0; overflow: hidden; background: #1f1f1f; }
</style>
</head>
<body aria-label=""></body>
<script>
(function () {
  var base = "BASE_URL";
  globalThis._VSCODE_WEB_BOOTSTRAP_ = {
    quality: "stable",
    commit: "COMMIT",
    baseUrl: base,
    trustedTypesPolicy: undefined
  };
  globalThis._VSCODE_FILE_ROOT = base + "/out/";
  try {
    var stored = localStorage.getItem('vscode.nls.locale');
    if (!stored) {
      var language = (navigator.language || 'en').toLowerCase();
      if (language.indexOf('zh-tw') === 0 || language.indexOf('zh-hk') === 0 || language === 'zh-mo' || language.indexOf('zh-hant') === 0) {
        localStorage.setItem('vscode.nls.locale', 'zh-tw');
      } else if (language.indexOf('zh') === 0) {
        localStorage.setItem('vscode.nls.locale', 'zh-cn');
      }
    }
  } catch (error) { }
  if (matchMedia && matchMedia('(prefers-color-scheme: light)').matches) {
    try { localStorage.setItem('vscode-theme-preference', 'light'); } catch (error) { }
  }
})();
</script>
<script>
(function () {
  if (!Promise.withResolvers) {
    Promise.withResolvers = function () {
      var resolve, reject;
      var promise = new Promise(function (res, rej) { resolve = res; reject = rej; });
      return { promise: promise, resolve: resolve, reject: reject };
    };
  }
  if (!Array.prototype.toSorted) {
    Array.prototype.toSorted = function (compare) { var copy = this.slice(); copy.sort(compare); return copy; };
  }
  if (!Array.prototype.toReversed) {
    Array.prototype.toReversed = function () { return this.slice().reverse(); };
  }
  if (!Array.prototype.with) {
    Array.prototype.with = function (index, value) {
      var copy = this.slice();
      var position = index >= 0 ? index : copy.length + index;
      copy[position] = value;
      return copy;
    };
  }
  if (!String.prototype.toWellFormed) {
    String.prototype.toWellFormed = function () { return String(this); };
  }
  if (!URL.canParse) {
    URL.canParse = function (url, base) {
      try { new URL(url, base); return true; } catch (error) { return false; }
    };
  }
  if (!AbortSignal.timeout) {
    AbortSignal.timeout = function (ms) {
      var controller = new AbortController();
      setTimeout(function () { controller.abort(new DOMException('TimeoutError', 'TimeoutError')); }, ms);
      return controller.signal;
    };
  }
})();
</script>
<script src="nls.messages.js"></script>
<script>
  globalThis.__ANDROID_STORE_EXTENSIONS__ = [];
</script>
<script type="module">
  import { create, URI } from "BASE_URL/out/vs/workbench/workbench.web.main.internal.js";
  const product = PRODUCT_JSON;
  const extra = globalThis.__ANDROID_STORE_EXTENSIONS__ || [];
  const additional = ADDITIONAL_JSON.concat(extra).map(function (value) { return URI.parse(String(value)); });
  setTimeout(function () {
    try {
      var node = document.getElementById('vscode-workbench-builtin-extensions');
      var raw = node ? node.getAttribute('data-settings') : '';
      var parsed = JSON.parse(raw);
      var ids = parsed.map(function (entry) { return entry.extensionPath; }).slice(0, 8);
      console.log('[android-ui] builtin count=' + parsed.length + ' sample=' + ids.join(','));
    } catch (error) {
      console.log('[android-ui] builtin parse failed ' + error);
    }
  }, 15000);
  setTimeout(function () {
    import(globalThis._VSCODE_FILE_ROOT + 'vs/workbench/api/worker/extensionHostWorkerMain.js').then(function () {
      console.log('[android-ui] worker import ok');
    }, function (error) {
      console.log('[android-ui] worker import failed ' + error);
    });
  }, 20000);
  setTimeout(function () {
    try {
      var text = (document.body.innerText || '').slice(0, 800).replace(/\s+/g, ' ');
      console.log('[android-ui] ' + text);
      console.log('[android-ui] workbench=' + document.querySelectorAll('.monaco-workbench').length);
    } catch (error) {
      console.log('[android-ui] probe failed ' + error);
    }
  }, 25000);
  try {
    create(document.body, {
      configuration: {
        productConfiguration: product,
        folderUri: URI.parse("android:/"),
        additionalBuiltinExtensions: additional,
        configurationDefaults: product.configurationDefaults || {},
        initialColorScheme: "dark",
        developmentOptions: {}
      },
      workspaceProvider: {
        workspace: { folderUri: URI.parse("android:/") },
        trusted: true,
        open: function () { return Promise.resolve(true); }
      }
    });
  } catch (error) {
    console.error("workbench failed to start", error);
  }
</script>
</html>
"""

product["additionalBuiltinExtensions"] = [
    {
        "scheme": "https",
        "authority": "appassets.androidplatform.net",
        "path": value.replace("https://appassets.androidplatform.net", "")
    }
    for value in additional
]

html = html.replace("BUILTIN_JSON", builtin_json.replace('"', "&quot;"))
html = html.replace("BASE_URL", base)
html = html.replace("COMMIT", commit)
html = html.replace("PRODUCT_JSON", json.dumps(product, ensure_ascii=False))
html = html.replace("ADDITIONAL_JSON", json.dumps(additional, ensure_ascii=False))

os.makedirs("app/src/main/assets/vscode-official", exist_ok=True)
open("app/src/main/assets/vscode-official/index.html", "w", encoding="utf-8").write(html)
print("wrote official index.html", len(html))