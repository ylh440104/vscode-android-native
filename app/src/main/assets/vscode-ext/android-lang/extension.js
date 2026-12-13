const NATIVE_ORIGIN = 'https://appassets.androidplatform.net';
const vscode = require('vscode');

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

async function call(path) {
  const base = await nativeBase();
  const response = await fetch(base + path, { cache: 'no-store' });
  const text = await response.text();
  return text ? JSON.parse(text) : null;
}

function activate(context) {
  const selector = { scheme: 'android' };
  const diagnostics = vscode.languages.createDiagnosticCollection('android-lang');
  const timers = new Map();

  context.subscriptions.push(vscode.languages.registerCompletionItemProvider(selector, {
    provideCompletionItems: async function (document, position) {
      const items = await call('/native/lang/complete?path=' + encodeURIComponent(document.uri.path) + '&line=' + position.line + '&column=' + position.character);
      if (!items) {
        return [];
      }
      return items.map(function (item) {
        const completion = new vscode.CompletionItem(item.label, item.kind);
        completion.detail = item.detail;
        return completion;
      });
    }
  }));

  context.subscriptions.push(vscode.languages.registerHoverProvider(selector, {
    provideHover: async function (document, position) {
      const result = await call('/native/lang/hover?path=' + encodeURIComponent(document.uri.path) + '&line=' + position.line + '&column=' + position.character);
      if (!result) {
        return null;
      }
      return new vscode.Hover(result.contents.map(function (value) {
        return new vscode.MarkdownString(value);
      }));
    }
  }));

  context.subscriptions.push(vscode.languages.registerDocumentSymbolProvider(selector, {
    provideDocumentSymbols: async function (document) {
      const items = await call('/native/lang/symbols?path=' + encodeURIComponent(document.uri.path));
      if (!items) {
        return [];
      }
      return items.map(function (item) {
        const line = Math.max(0, (item.line || 1) - 1);
        const range = new vscode.Range(line, 0, line, 0);
        return new vscode.DocumentSymbol(item.name, '', item.kind, range, range);
      });
    }
  }));

  function refresh(document) {
    if (document.uri.scheme !== 'android') {
      return;
    }
    const key = document.uri.toString();
    if (timers.has(key)) {
      clearTimeout(timers.get(key));
    }
    timers.set(key, setTimeout(async function () {
      timers.delete(key);
      const items = await call('/native/lang/diagnostics?path=' + encodeURIComponent(document.uri.path));
      if (!items) {
        return;
      }
      diagnostics.set(document.uri, items.map(function (item) {
        const line = Math.max(0, item.line || 0);
        const start = Math.max(0, item.column || 0);
        const range = new vscode.Range(line, start, line, start + 1);
        return new vscode.Diagnostic(range, item.message, item.severity === 0 ? vscode.DiagnosticSeverity.Error : vscode.DiagnosticSeverity.Warning);
      }));
    }, 400));
  }

  context.subscriptions.push(vscode.workspace.onDidOpenTextDocument(refresh));
  context.subscriptions.push(vscode.workspace.onDidChangeTextDocument(function (event) {
    refresh(event.document);
  }));
  context.subscriptions.push(vscode.workspace.onDidSaveTextDocument(refresh));
  context.subscriptions.push(vscode.commands.registerCommand('androidLang.refresh', function () {
    vscode.workspace.textDocuments.forEach(refresh);
  }));
  vscode.workspace.textDocuments.forEach(refresh);
}

function deactivate() {}

module.exports = { activate: activate, deactivate: deactivate };
