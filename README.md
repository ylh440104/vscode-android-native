# VS Code for Android

A native Android shell that hosts the real VS Code web workbench and serves it from a Kotlin
backend. Everything that powers the editor runs on the device: no network, no Node, no JVM.

## Architecture

```
Android app (dev.ylh.vscode)
└── WebView
    └── VS Code web workbench 1.91.1 (official build, 77 built-in extensions)
        ├── android-fs    FileSystemProvider("android") -> /native/fs/*
        ├── android-term  Pseudoterminal                -> /native/term/exec
        ├── android-git   SCM provider, commit, push    -> /native/git/*
        └── android-lsp   Language client (JSON-RPC)    -> /native/lsp/send, /native/lsp/poll
Native backend (Kotlin)
├── NativeFs            list, stat, read, write, mkdir, delete, rename
├── NativeHttpServer    loopback HTTP on 127.0.0.1:8123
├── LspBridge           duplex message queue, file uri translation, process and tcp sessions
├── GitRepo / GitWriter branch, status, log, blobs, trees, commits, index v2, refs
├── GitHubClient        push through the github rest api
├── LanguageService     completion, hover, symbols, diagnostics for the built in server
└── LspServer           in process language server used when no native server matches
```

The WebView loads the workbench over `https://appassets.androidplatform.net` from APK assets.
All native calls go through `http://127.0.0.1:8123/native/*`. Client to server messages are posted
to `/native/lsp/send?language=<id>`, server to client messages are collected from
`/native/lsp/poll`, which makes the transport duplex while staying on plain http.

## Language servers

| language | server | transport | runtime |
|---|---|---|---|
| go | gopls 0.19 | tcp (`gopls serve -listen`) | bundled go toolchain |
| markdown, kotlin, java, typescript, python, json, css, html, xml, shell | LspServer | in process | kotlin |
| rust, c, cpp | rust-analyzer, clangd | process | not bundled |

### Bundled go toolchain

`gopls` shells out to the `go` command to load packages, so the go toolchain ships in the APK:

* `lib/arm64-v8a/libgo.so` - the `go` command, exposed as `files/goroot/bin/go` through a symlink
* `lib/arm64-v8a/libgo_tool_*.so` - `compile`, `asm`, `link`, `pack`, `cgo` and friends, linked into
  `files/goroot/pkg/tool/android_arm64/`
* `assets/goroot.zip` - the standard library sources, `VERSION` and `go.env`, extracted on first launch

Executables live in `nativeLibraryDir` because android only allows executing binaries from there;
the symlinks keep the layout the go command expects. `GOROOT`, `GOCACHE`, `GOPATH`, `HOME` and `PATH`
are injected into the language server process.

## Languages

English, Simplified Chinese and Traditional Chinese. The workbench locale is selected from
`navigator.language` (zh-CN, zh-TW, zh-HK, zh-MO, zh-Hant) and the matching nls bundle is
generated at build time from the bundled language packs.

## Build

GitHub Actions builds the debug APK on every push to main:

```
Fetch the vscode-web 1.91.1 distribution into app/src/main/assets/vscode
Fetch the zh-hans and zh-hant language packs into app/src/main/assets/vscode-ext
Cross build gopls and the go toolchain for android/arm64 with the NDK
Generate index.html, the chinese nls bundles and filter the extension list
gradle :app:assembleDebug
```

## Notes

Telemetry and update checks are disabled in the product configuration and the workbench version is
pinned. Rust and C/C++ language servers are not bundled: rust-analyzer needs the rust toolchain and
clangd needs an LLVM build, both far larger than the go toolchain.
