const NATIVE_ORIGIN = 'https://appassets.androidplatform.net';
const vscode = require('vscode');

const API = NATIVE_ORIGIN + '/native/fs/';
let nativePort = 0;

async function nativeBase() {
  if (nativePort) {
    return 'http://127.0.0.1:' + nativePort;
  }
  const response = await fetch(NATIVE_ORIGIN + '/native/config', { cache: 'no-store' });
  const config = await response.json();
  nativePort = config.port;
  return 'http://127.0.0.1:' + nativePort;
}

async function request(action, params) {
  const search = new URLSearchParams(params || {}).toString();
  const response = await fetch(API + action + '?' + search, { cache: 'no-store' });
  if (!response.ok) {
    throw vscode.FileSystemError.FileNotFound(search);
  }
  const text = await response.text();
  return text ? JSON.parse(text) : {};
}

class AndroidFileSystemProvider {
  constructor() {
    this.emitter = new vscode.EventEmitter();
    this.onDidChangeFile = this.emitter.event;
  }

  watch() {
    return new vscode.Disposable(function () {});
  }

  async stat(uri) {
    const info = await request('stat', { path: uri.path });
    if (!info.exists) {
      throw vscode.FileSystemError.FileNotFound(uri);
    }
    return {
      type: info.isDirectory ? vscode.FileType.Directory : vscode.FileType.File,
      ctime: info.ctime || 0,
      mtime: info.mtime || 0,
      size: info.size || 0
    };
  }

  async readDirectory(uri) {
    const result = await request('list', { path: uri.path });
    const entries = result.entries || [];
    return entries.map(function (entry) {
      return [entry.name, entry.isDirectory ? vscode.FileType.Directory : vscode.FileType.File];
    });
  }

  async readFile(uri) {
    const response = await fetch(API + 'read?path=' + encodeURIComponent(uri.path), { cache: 'no-store' });
    if (!response.ok) {
      throw vscode.FileSystemError.FileNotFound(uri);
    }
    const buffer = await response.arrayBuffer();
    return new Uint8Array(buffer);
  }

  async writeFile(uri, content) {
    const base = await nativeBase();
    const response = await fetch(base + '/native/fs/write?path=' + encodeURIComponent(uri.path), {
      method: 'POST',
      headers: { 'Content-Type': 'text/plain;charset=UTF-8' },
      body: content
    });
    if (!response.ok) {
      throw vscode.FileSystemError.Unavailable(uri);
    }
    this.emitter.fire([{ type: vscode.FileChangeType.Changed, uri: uri }]);
  }

  async createDirectory(uri) {
    await request('mkdir', { path: uri.path });
    this.emitter.fire([{ type: vscode.FileChangeType.Created, uri: uri }]);
  }

  async delete(uri, options) {
    await request('delete', { path: uri.path });
    this.emitter.fire([{ type: vscode.FileChangeType.Deleted, uri: uri }]);
  }

  async rename(from, to, options) {
    await request('rename', { from: from.path, to: to.path });
    this.emitter.fire([{ type: vscode.FileChangeType.Deleted, uri: from }]);
    this.emitter.fire([{ type: vscode.FileChangeType.Created, uri: to }]);
  }
}

function registerSearch(context) {
  const provider = {
    provideTextSearchResults: async function (query, options, progress, token) {
      const params = {
        query: query.pattern,
        regex: query.isRegExp ? 'true' : 'false',
        case: query.isCaseSensitive ? 'true' : 'false',
        limit: '300'
      };
      const result = await request('search', params);
      const matches = result.matches || [];
      for (const match of matches) {
        if (token && token.isCancellationRequested) {
          break;
        }
        const line = Number(match.line) || 0;
        const column = Number(match.column) || 0;
        const length = Number(match.length) || 1;
        progress.report({
          uri: vscode.Uri.parse('android:' + match.path),
          ranges: [new vscode.Range(line, column, line, column + length)],
          preview: {
            text: String(match.text || ''),
            matches: [new vscode.Range(0, column, 0, column + length)]
          }
        });
      }
      return { limitHit: Boolean(result.limitHit) };
    }
  };
  try {
    context.subscriptions.push(vscode.workspace.registerTextSearchProvider('android', provider));
    console.log('[android-fs] text search registered');
  } catch (error) {
    console.log('[android-fs] text search unavailable ' + error);
  }
}

function activate(context) {
  const provider = new AndroidFileSystemProvider();
  context.subscriptions.push(vscode.workspace.registerFileSystemProvider('android', provider, { isCaseSensitive: true }));
  console.log('[android-fs] provider registered');
  registerSearch(context);
  context.subscriptions.push(vscode.commands.registerCommand('androidFs.openWorkspace', async function () {
    await vscode.commands.executeCommand('vscode.openFolder', vscode.Uri.parse('android:/'), { forceNewWindow: false });
  }));
  setTimeout(function () {
    const folders = vscode.workspace.workspaceFolders;
    if (!folders || folders.length === 0) {
      vscode.commands.executeCommand('vscode.openFolder', vscode.Uri.parse('android:/'), { forceNewWindow: false });
      return;
    }
    provider.emitter.fire([{ type: vscode.FileChangeType.Changed, uri: vscode.Uri.parse('android:/') }]);
    setTimeout(function () {
      provider.emitter.fire([{ type: vscode.FileChangeType.Changed, uri: vscode.Uri.parse('android:/') }]);
      vscode.commands.executeCommand('vscode.open', vscode.Uri.parse('android:/README.md')).then(null, function () {});
      vscode.workspace.openTextDocument(vscode.Uri.parse('android:/README.md')).then(function (document) {
        vscode.window.showTextDocument(document, { preview: false, preserveFocus: false });
        console.log('[android-fs] opened README.md with ' + document.lineCount + ' lines');
      }).catch(function (error) {
        console.log('[android-fs] open failed: ' + error);
      });
      setTimeout(function () {
        vscode.commands.executeCommand('vscode.open', vscode.Uri.parse('android:/src/main.kt')).then(null, function () {});
        setTimeout(function () {
          vscode.commands.executeCommand('vscode.open', vscode.Uri.parse('android:/main.go')).then(null, function () {});
        }, 800);
        setTimeout(function () {
          vscode.commands.executeCommand('vscode.open', vscode.Uri.parse('android:/src/main.rs')).then(null, function () {});
        }, 1600);
      }, 800);
    }, 1500);
  }, 1200);
}

function deactivate() {}

module.exports = { activate: activate, deactivate: deactivate };