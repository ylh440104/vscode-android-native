# VS Code for Android

A native Android app that hosts the official Microsoft VS Code 1.150.0 web workbench and backs it
with a Kotlin engine. Everything runs on the device: no Node, no JVM, no network.

The workbench assets are decompiled from the official Windows build (installer / portable archive,
commit `c1c08d4bc3`): `out/vs`, `product.json` and the built-in extensions. The web entry bundle,
localized nls bundles and media come from Microsoft's CDN pinned to the same commit.

## Architecture

```
Android app (dev.ylh.vscode)
└── WebView
    └── VS Code web workbench 1.150.0 (official build)
        ├── android-fs    FileSystemProvider("android") -> /native/fs/*
        ├── android-term  Pseudoterminal on a persistent sh session -> /native/term/*
        ├── android-git   SCM, history tree, branches, stash, tags, remote -> /native/git/*
        ├── android-lsp   Language client (JSON-RPC) -> /native/lsp/send, /native/lsp/poll
        ├── android-ext   Toolchain and store panel
        └── android-task  Task provider with custom execution -> /native/term/*
Native backend (Kotlin)
├── NativeFs            list, stat, read, write, mkdir, delete, rename, search
├── NativeGit           JGit: status, log, branches, checkout, stage, commit, diff,
│                       stash, tags, merge, fetch, pull, push
├── ShellSession        persistent interactive sh session per terminal
├── NativeHttpServer    loopback HTTP on 127.0.0.1:8123
├── LspBridge           duplex message queue, file uri translation, process and tcp sessions
├── LanguageService     completion, hover, symbols, diagnostics for the built in server
└── LspServer           in process language server used when no native server matches
```

## Native features

| area | implementation | endpoints |
|---|---|---|
| Explorer / editors | FileSystemProvider | `/native/fs/*` |
| Search | native scanner registered as TextSearchProvider | `/native/fs/search` |
| Terminal | persistent `/system/bin/sh` session, line editing in the pty | `/native/term/start|write|read|stop` |
| Source control | SCM resource groups (staged / working tree) in tree mode | `/native/git/status` |
| Commit history | collapsible tree: commits expand into changed files | `/native/git/log`, `/native/git/commit/files` |
| Diffs | working tree, staged and per commit | `/native/git/diff` |
| Branches | create, delete, checkout, merge | `/native/git/branch/*`, `/native/git/merge` |
| Stash / tags | create, list, apply, pop, tag | `/native/git/stash`, `/native/git/tag*` |
| Remote | origin setup, fetch, pull, push over JGit | `/native/git/remote|fetch|pull|push-remote` |
| Tasks | TaskProvider with CustomExecution pseudoterminal | `/native/term/*` |
| Language services | gopls, rust-analyzer, clangd or the built in server | `/native/lsp/*` |
| Toolchains / store | go and rust packs, extension marketplace proxy | `/native/ext/*`, `/native/store/*` |
| Localization | zh-cn / zh-tw / en picked from the system language | bundled nls bundles |

## AI

Bring your own key. Providers are managed from the AI: 模型管理 panel and stored in files/ai-models.json.

| protocol | request | tool calls |
|---|---|---|
| OpenAI Chat Completions | /v1/chat/completions | tool_calls |
| OpenAI Responses | /v1/responses | function_call |
| Anthropic Messages | /v1/messages | tool_use |
| Google Gemini | /models/{model}:generateContent | functionCall |

Key pools rotate between enabled keys, skip keys marked unavailable, and retire a key after three consecutive failures. Custom headers and model parameters apply per provider. The agent tools (read, write, search, shell, git) are declared to the model and executed through the native endpoints, with confirmation for write and shell actions.

Copilot itself is not available: it needs a Microsoft account and service.

Not implementable natively: debug adapters, remote development, cloud sync, Copilot services.

## Language servers

| language | server | transport | runtime |
|---|---|---|---|
| go | gopls 0.19 | tcp (`gopls serve -listen`) | bundled go toolchain |
| markdown, kotlin, java, typescript, python, json, css, html, xml, shell | LspServer | in process | kotlin |
| rust, c, cpp | rust-analyzer, clangd | process | not bundled |

### Language extension packs

Toolchains are optional extensions. The APK ships without any language server and falls back to the
built in `LspServer`; installing a pack switches the language to the real server.

Packs are published on the [toolchains release](https://github.com/ylh440104/vscode-android-native/releases/tag/toolchains):

| pack | languages | contents |
|---|---|---|
| `go-toolchain.zip` | go | `gopls`, the `go` command, the compiler tools and the go standard library |

Import from the command palette with `Android: 导入语言扩展` (the file picker accepts a zip), list and
remove with `Android: 管理语言扩展`. Packs are extracted to `files/extensions/<id>/` next to a
`manifest.json`:

```json
{"id":"go","name":"Go 语言支持","version":"1.0.0","languages":["go"],
 "binaries":{"gopls":"bin/gopls","go":"bin/go"},"goroot":"goroot"}
```

Executables run straight from the extension directory, so the app targets sdk 28 (android blocks
exec from app data for target sdk 29 and newer). `GOROOT`, `GOCACHE`, `GOPATH`, `HOME` and `PATH` are
derived from the manifest and injected into the language server process.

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