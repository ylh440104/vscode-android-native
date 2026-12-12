import json
import os

root = "app/src/main/assets/vscode"

product = {
    "nameShort": "Code",
    "nameLong": "Code",
    "applicationName": "code",
    "dataFolderName": ".vscode",
    "version": "1.91.1",
    "commit": "f1e16e1e6214d7c44d078b1f0607b2388f29d729",
    "quality": "stable",
    "enableTelemetry": False,
    "configurationDefaults": {
        "workbench.colorTheme": "Default Dark Modern",
        "telemetry.telemetryLevel": "off",
        "update.mode": "none",
        "extensions.autoUpdate": False,
        "extensions.autoCheckUpdates": False,
        "workbench.startupEditor": "none",
        "workbench.tips.enabled": False,
        "workbench.welcomePage.walkthroughs.openOnInstall": False
    },
    "extensionsGallery": {
        "serviceUrl": "https://open-vsx.org/vscode/gallery",
        "itemUrl": "https://open-vsx.org/vscode/item",
        "resourceUrlTemplate": "https://open-vsx.org/vscode/unpkg/{publisher}/{name}/{version}/{path}"
    },
    "folderUri": {
        "scheme": "android",
        "path": "/"
    },
    "additionalBuiltinExtensions": [
        {
            "scheme": "https",
            "authority": "appassets.androidplatform.net",
            "path": "/assets/vscode-ext/android-fs"
        },
        {
            "scheme": "https",
            "authority": "appassets.androidplatform.net",
            "path": "/assets/vscode-ext/android-term"
        },
        {
            "scheme": "https",
            "authority": "appassets.androidplatform.net",
            "path": "/assets/vscode-ext/android-git"
        },
        {
            "scheme": "https",
            "authority": "appassets.androidplatform.net",
            "path": "/assets/vscode-ext/android-lang"
        },
        {
            "scheme": "https",
            "authority": "appassets.androidplatform.net",
            "path": "/assets/vscode-ext/lang-zh-hans"
        },
        {
            "scheme": "https",
            "authority": "appassets.androidplatform.net",
            "path": "/assets/vscode-ext/lang-zh-hant"
        }
    ]
}

html = """<!DOCTYPE html>
<html>
<head>
<meta charset="utf-8" />
<meta name="color-scheme" content="dark" />
<meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, minimum-scale=1.0, user-scalable=no">
<meta id="vscode-workbench-web-configuration" data-settings="{}">
<link rel="icon" href="resources/server/favicon.ico" type="image/x-icon" />
<link data-name="vs/workbench/workbench.web.main" rel="stylesheet" href="out/vs/workbench/workbench.web.main.css">
</head>
<body aria-label=""></body>
<script>
(function () {
  var language = (navigator.language || 'en').toLowerCase();
  var locale = 'en';
  if (language.indexOf('zh') === 0) {
    locale = (language.indexOf('tw') >= 0 || language.indexOf('hk') >= 0 || language.indexOf('mo') >= 0 || language.indexOf('hant') >= 0) ? 'zh-tw' : 'zh-cn';
  }
  if (!localStorage.getItem('vscode.nls.locale')) {
    localStorage.setItem('vscode.nls.locale', locale);
  }
})();
(function () {
  const original = window.matchMedia;
  window.matchMedia = function (query) {
    if (typeof query === 'string' && query.indexOf('prefers-color-scheme') >= 0) {
      return {
        matches: query.indexOf('dark') >= 0,
        media: query,
        onchange: null,
        addListener: function () {},
        removeListener: function () {},
        addEventListener: function () {},
        removeEventListener: function () {},
        dispatchEvent: function () { return false; }
      };
    }
    return original.apply(window, arguments);
  };
})();
</script>
<script src="out/vs/loader.js"></script>
<script src="out/vs/webPackagePaths.js"></script>
<script>
window.product = __PRODUCT__;
const baseUrl = new URL('.', window.location.href).toString();
Object.keys(self.webPackagePaths).forEach(function (key) {
  self.webPackagePaths[key] = baseUrl + "node_modules/" + key + "/" + self.webPackagePaths[key];
});
require.config({ baseUrl: new URL('out', baseUrl).toString(), recordStats: true, paths: self.webPackagePaths });
</script>
<script>
(function () {
  var locale = localStorage.getItem('vscode.nls.locale') || 'en';
  var file = 'out/vs/workbench/workbench.web.main.nls.js';
  if (locale === 'zh-cn') {
    file = 'out/vs/workbench/workbench.web.main.nls.zh-cn.js';
  } else if (locale === 'zh-tw') {
    file = 'out/vs/workbench/workbench.web.main.nls.zh-tw.js';
  }
  document.write('<script src="' + file + '"><\/script>');
})();
</script>
<script src="out/vs/workbench/workbench.web.main.js"></script>
<script src="out/vs/code/browser/workbench/workbench.js"></script>
</html>
"""

html = html.replace("__PRODUCT__", json.dumps(product))
if not os.path.isdir(root):
    raise SystemExit("missing " + root)
with open(os.path.join(root, "index.html"), "w", encoding="utf-8") as handle:
    handle.write(html)
print("index.html written", len(html))
