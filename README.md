# VS Code for Android

A native Android shell that hosts the real VS Code web workbench and serves it from a Kotlin backend.

## Architecture

```
Android app (dev.ylh.vscode)
└── WebView
    └── VS Code web workbench 1.91.1 (official build, 77 built-in extensions)
        ├── android-fs    FileSystemProvider("android") -> /native/fs/*
        ├── android-term  Pseudoterminal                -> /native/term/exec
        ├── android-git   SCM provider, commit, push    -> /native/git/*
        └── android-lsp   Language client (JSON-RPC)    -> /native/lsp
Native backend (Kotlin)
├── NativeFs            list, stat, read, write, mkdir, delete, rename
├── NativeHttpServer    loopback HTTP on 127.0.0.1 with POST bodies
├── GitRepo / GitWriter branch, status, log, blobs, trees, commits, index v2, refs
├── GitHubClient        push through the GitHub rest api
├── LanguageService     completion, hover, symbols, diagnostics
└── LspServer           initialize, completion, hover, symbols, definition,
                        references, rename, formatting, highlights, folding,
                        signature help, semantic tokens, pull diagnostics
```

The WebView loads the workbench over `https://appassets.androidplatform.net` from APK assets;
all native calls go through `http://127.0.0.1:<port>/native/*`, which is served by a Kotlin
`ServerSocket` started with the activity.

## Languages

English, Simplified Chinese and Traditional Chinese. The workbench locale is selected from
`navigator.language` (zh-CN, zh-TW, zh-HK, zh-MO, zh-Hant) and the matching nls bundle is
generated at build time from the bundled language packs.

## Build

GitHub Actions builds the debug APK on every push to main.

```
Fetch the vscode-web 1.91.1 distribution into app/src/main/assets/vscode
Fetch the zh-hans and zh-hant language packs into app/src/main/assets/vscode-ext
Generate index.html, the Chinese nls bundles and filter the extension list
gradle :app:assembleDebug
```

## Notes

Telemetry and update checks are disabled in the product configuration, and the workbench
version is pinned. Language services are implemented by the native LSP server; running
compiler grade servers would require bundling a Node or JVM runtime.
