const NATIVE_ORIGIN = 'https://appassets.androidplatform.net';
const vscode = require('vscode');

const SELECTOR = { scheme: 'android' };

let nativeConfig = null;
let nextId = 1;
let pollStarted = false;
const pending = new Map();

async function nativeBase() {
  if (nativeConfig) {
    return 'http://127.0.0.1:' + nativeConfig.port;
  }
  const response = await fetch(NATIVE_ORIGIN + '/native/config', { cache: 'no-store' });
  nativeConfig = await response.json();
  return 'http://127.0.0.1:' + nativeConfig.port;
}

async function sendRaw(message, languageId) {
  const base = await nativeBase();
  const response = await fetch(base + '/native/lsp/send?language=' + encodeURIComponent(languageId || ''), {
    method: 'POST',
    headers: { 'Content-Type': 'text/plain;charset=UTF-8' },
    body: JSON.stringify(message)
  });
  return response.ok;
}

function toRange(range) {
  return new vscode.Range(
    range.start.line,
    range.start.character,
    range.end.line,
    range.end.character
  );
}

function toLocation(item) {
  return new vscode.Location(vscode.Uri.parse(item.uri), toRange(item.range));
}

function applyPublishedDiagnostics(collection, params) {
  const uri = vscode.Uri.parse(params.uri);
  const items = (params.diagnostics || []).map(function (item) {
    const severity = item.severity === 1 ? vscode.DiagnosticSeverity.Error : vscode.DiagnosticSeverity.Warning;
    const diagnostic = new vscode.Diagnostic(toRange(item.range), item.message, severity);
    diagnostic.source = 'android-lsp';
    return diagnostic;
  });
  collection.set(uri, items);
}

async function answerServerRequest(message, language) {
  let result = null;
  if (message.method === 'workspace/configuration') {
    result = [{}];
  } else if (message.method === 'workspace/workspaceFolders') {
    result = [{ uri: 'android:/', name: 'workspace' }];
  }
  await sendRaw({ jsonrpc: '2.0', id: message.id, result: result }, language);
}

function startPolling(collection) {
  if (pollStarted) {
    return;
  }
  pollStarted = true;
  setInterval(async function () {
    try {
      const base = await nativeBase();
      const response = await fetch(base + '/native/lsp/poll', { cache: 'no-store' });
      const data = await response.json();
      for (const entry of (data.messages || [])) {
        const message = entry.message || entry;
        const language = entry.language || '';
        if (!message) {
          continue;
        }
        if (message.id !== undefined && message.method) {
          await answerServerRequest(message, language);
          continue;
        }
        if (message.id !== undefined && pending.has(message.id)) {
          const pendingEntry = pending.get(message.id);
          pending.delete(message.id);
          if (message.error) {
            pendingEntry.reject(new Error(message.error.message || 'lsp error'));
          } else {
            pendingEntry.resolve(message.result);
          }
        } else if (message.method === 'textDocument/publishDiagnostics') {
          applyPublishedDiagnostics(collection, message.params || {});
        } else if (message.method === 'window/showMessage') {
          const text = message.params && message.params.message ? message.params.message : '';
          console.log('[android-lsp] showMessage: ' + String(text).slice(0, 300));
        } else if (message.method === 'window/logMessage') {
          const text = message.params && message.params.message ? message.params.message : '';
          console.log('[android-lsp] logMessage: ' + String(text).slice(0, 300));
        } else if (message.method) {
          console.log('[android-lsp] notification ' + message.method);
        }
      }
    } catch (error) {
      // transport is idle while the workbench boots
    }
  }, 300);
}

const handshakes = new Map();

async function initializeServer(key) {
  await nativeBase();
  const id = nextId++;
  const promise = new Promise(function (resolve, reject) {
    pending.set(id, { resolve: resolve, reject: reject });
  });
  const params = {
    processId: null,
    rootUri: 'android:/',
    rootPath: null,
    workspaceFolders: [{ uri: 'android:/', name: 'workspace' }],
    capabilities: {}
  };
  await sendRaw({
    jsonrpc: '2.0',
    id: id,
    method: 'initialize',
    params: params
  }, key);
  const timeout = new Promise(function (resolve, reject) {
    setTimeout(function () {
      reject(new Error('init timeout'));
    }, 30000);
  });
  const result = await Promise.race([promise, timeout]);
  await sendRaw({ jsonrpc: '2.0', method: 'initialized', params: {} }, key);
  const name = result && result.serverInfo ? result.serverInfo.name : 'unknown';
  console.log('[android-lsp] server for ' + key + ': ' + name);
}

function ensureInitialized(languageId) {
  const key = languageId || '';
  if (key === '') {
    return Promise.resolve();
  }
  if (!handshakes.has(key)) {
    const handshake = initializeServer(key).catch(function (error) {
      handshakes.delete(key);
      console.log('[android-lsp] init failed for ' + key + ': ' + error);
    });
    handshakes.set(key, handshake);
  }
  return handshakes.get(key);
}

async function request(method, params, languageId) {
  await ensureInitialized(languageId);
  const id = nextId++;
  const promise = new Promise(function (resolve, reject) {
    pending.set(id, { resolve: resolve, reject: reject });
  });
  await sendRaw({ jsonrpc: '2.0', id: id, method: method, params: params || {} }, languageId);
  const timeout = new Promise(function (resolve, reject) {
    setTimeout(function () {
      reject(new Error('lsp timeout for ' + method));
    }, 6000);
  });
  return Promise.race([promise, timeout]);
}

function notify(method, params, languageId) {
  sendRaw({ jsonrpc: '2.0', method: method, params: params || {} }, languageId).catch(function () {});
}

function activate(context) {
  const collection = vscode.languages.createDiagnosticCollection('android-lsp');
  const timers = new Map();
  startPolling(collection);

  async function initialize() {
    const result = await request('initialize', { processId: null, rootUri: 'android:/', capabilities: {} }, '');
    notify('initialized', {}, '');
    console.log('[android-lsp] initialized with ' + (result && result.serverInfo ? result.serverInfo.name : 'server'));
  }

  initialize().catch(function (error) {
    console.log('[android-lsp] initialize failed ' + error);
  });

  const pullDiagnosticLanguages = ['markdown', 'plaintext', 'kotlin', 'java', 'javascript', 'typescript', 'python', 'json', 'css', 'html', 'xml', 'shell', 'c', 'cpp', ''];

  function refreshDiagnostics(document) {
    if (document.uri.scheme !== 'android') {
      return;
    }
    if (pullDiagnosticLanguages.indexOf(document.languageId) < 0) {
      return;
    }
    const key = document.uri.toString();
    if (timers.has(key)) {
      clearTimeout(timers.get(key));
    }
    timers.set(key, setTimeout(async function () {
      timers.delete(key);
      try {
        const report = await request('textDocument/diagnostic', { textDocument: { uri: key } }, document.languageId);
        const items = (report && report.items) || [];
        collection.set(document.uri, items.map(function (item) {
          const severity = item.severity === 1 ? vscode.DiagnosticSeverity.Error : vscode.DiagnosticSeverity.Warning;
          const diagnostic = new vscode.Diagnostic(toRange(item.range), item.message, severity);
          diagnostic.source = 'android-lsp';
          return diagnostic;
        }));
      } catch (error) {
        console.log('[android-lsp] diagnostics failed ' + error);
      }
    }, 350));
  }

  async function syncDocument(document) {
    await ensureInitialized(document.languageId);
    notify('textDocument/didOpen', {
      textDocument: {
        uri: document.uri.toString(),
        languageId: document.languageId,
        version: document.version,
        text: document.getText()
      }
    }, document.languageId);
    refreshDiagnostics(document);
  }

  context.subscriptions.push(vscode.workspace.onDidOpenTextDocument(function (document) {
    if (document.uri.scheme === 'android') {
      syncDocument(document);
    }
  }));
  context.subscriptions.push(vscode.workspace.onDidChangeTextDocument(function (event) {
    if (event.document.uri.scheme !== 'android') {
      return;
    }
    notify('textDocument/didChange', {
      textDocument: { uri: event.document.uri.toString(), version: event.document.version },
      contentChanges: [{ text: event.document.getText() }]
    }, event.document.languageId);
    refreshDiagnostics(event.document);
  }));
  context.subscriptions.push(vscode.workspace.onDidCloseTextDocument(function (document) {
    if (document.uri.scheme !== 'android') {
      return;
    }
    notify('textDocument/didClose', { textDocument: { uri: document.uri.toString() } }, document.languageId);
    collection.delete(document.uri);
  }));

  context.subscriptions.push(vscode.languages.registerCompletionItemProvider(SELECTOR, {
    provideCompletionItems: async function (document, position) {
      const result = await request('textDocument/completion', {
        textDocument: { uri: document.uri.toString() },
        position: { line: position.line, character: position.character }
      }, document.languageId);
      return ((result && result.items) || []).map(function (item) {
        const completion = new vscode.CompletionItem(item.label, Math.max(0, (item.kind || 1) - 1));
        completion.detail = item.detail;
        completion.insertText = item.insertText || item.label;
        return completion;
      });
    }
  }, '.', ':', '('));

  context.subscriptions.push(vscode.languages.registerHoverProvider(SELECTOR, {
    provideHover: async function (document, position) {
      const result = await request('textDocument/hover', {
        textDocument: { uri: document.uri.toString() },
        position: { line: position.line, character: position.character }
      }, document.languageId);
      if (!result || !result.contents || !result.contents.value) {
        return undefined;
      }
      return new vscode.Hover(new vscode.MarkdownString(result.contents.value));
    }
  }));

  context.subscriptions.push(vscode.languages.registerDocumentSymbolProvider(SELECTOR, {
    provideDocumentSymbols: async function (document) {
      const items = await request('textDocument/documentSymbol', {
        textDocument: { uri: document.uri.toString() }
      }, document.languageId);
      return (items || []).map(function (item) {
        const range = toRange(item.range);
        return new vscode.DocumentSymbol(
          item.name,
          '',
          Math.max(0, (item.kind || 1) - 1),
          range,
          toRange(item.selectionRange || item.range)
        );
      });
    }
  }));

  context.subscriptions.push(vscode.languages.registerDefinitionProvider(SELECTOR, {
    provideDefinition: async function (document, position) {
      const items = await request('textDocument/definition', {
        textDocument: { uri: document.uri.toString() },
        position: { line: position.line, character: position.character }
      }, document.languageId);
      return (items || []).map(toLocation);
    }
  }));

  context.subscriptions.push(vscode.languages.registerReferenceProvider(SELECTOR, {
    provideReferences: async function (document, position) {
      const items = await request('textDocument/references', {
        textDocument: { uri: document.uri.toString() },
        position: { line: position.line, character: position.character },
        context: { includeDeclaration: true }
      }, document.languageId);
      return (items || []).map(toLocation);
    }
  }));

  context.subscriptions.push(vscode.languages.registerRenameProvider(SELECTOR, {
    provideRenameEdits: async function (document, position, newName) {
      const result = await request('textDocument/rename', {
        textDocument: { uri: document.uri.toString() },
        position: { line: position.line, character: position.character },
        newName: newName
      }, document.languageId);
      const edit = new vscode.WorkspaceEdit();
      if (!result || !result.changes) {
        return edit;
      }
      for (const uri of Object.keys(result.changes)) {
        for (const change of result.changes[uri]) {
          edit.replace(vscode.Uri.parse(uri), toRange(change.range), change.newText);
        }
      }
      return edit;
    }
  }));

  context.subscriptions.push(vscode.languages.registerDocumentFormattingEditProvider(SELECTOR, {
    provideDocumentFormattingEdits: async function () {
      return [];
    }
  }));

  const legend = new vscode.SemanticTokensLegend(
    ['keyword', 'string', 'number', 'comment', 'function', 'variable', 'type', 'class', 'operator'],
    []
  );

  context.subscriptions.push(vscode.languages.registerDocumentSemanticTokensProvider(SELECTOR, {
    provideDocumentSemanticTokens: async function (document) {
      const result = await request('textDocument/semanticTokens/full', {
        textDocument: { uri: document.uri.toString() }
      }, document.languageId);
      const data = (result && result.data) || [];
      return new vscode.SemanticTokens(new Uint32Array(data), 'android-lsp');
    }
  }, legend));

  context.subscriptions.push(vscode.languages.registerDocumentHighlightProvider(SELECTOR, {
    provideDocumentHighlights: async function (document, position) {
      const items = await request('textDocument/documentHighlight', {
        textDocument: { uri: document.uri.toString() },
        position: { line: position.line, character: position.character }
      }, document.languageId);
      return (items || []).map(function (item) {
        const kind = item.kind === 2 ? vscode.DocumentHighlightKind.Write : vscode.DocumentHighlightKind.Read;
        return new vscode.DocumentHighlight(toRange(item.range), kind);
      });
    }
  }));

  context.subscriptions.push(vscode.languages.registerFoldingRangeProvider(SELECTOR, {
    provideFoldingRanges: async function (document) {
      const items = await request('textDocument/foldingRange', {
        textDocument: { uri: document.uri.toString() }
      }, document.languageId);
      return (items || []).map(function (item) {
        return new vscode.FoldingRange(item.startLine, item.endLine, vscode.FoldingRangeKind.Region);
      });
    }
  }));

  context.subscriptions.push(vscode.languages.registerSignatureHelpProvider(SELECTOR, {
    provideSignatureHelp: async function (document, position) {
      const result = await request('textDocument/signatureHelp', {
        textDocument: { uri: document.uri.toString() },
        position: { line: position.line, character: position.character }
      }, document.languageId);
      if (!result || !result.signatures) {
        return undefined;
      }
      const help = new vscode.SignatureHelp();
      help.signatures = result.signatures.map(function (signature) {
        const information = new vscode.SignatureInformation(signature.label, new vscode.MarkdownString(signature.label));
        information.parameters = (signature.parameters || []).map(function (parameter) {
          return new vscode.ParameterInformation(parameter.label);
        });
        return information;
      });
      help.activeSignature = result.activeSignature || 0;
      help.activeParameter = result.activeParameter || 0;
      return help;
    }
  }, '(', ','));

  context.subscriptions.push(vscode.commands.registerCommand('androidLsp.restart', async function () {
    collection.clear();
    try {
      await request('shutdown', {}, '');
    } catch (error) {
      console.log('[android-lsp] restart ' + error);
    }
    await initialize();
    vscode.workspace.textDocuments.forEach(function (document) {
      if (document.uri.scheme === 'android') {
        syncDocument(document);
      }
    });
    vscode.window.showInformationMessage('Android LSP restarted');
  }));

  vscode.workspace.textDocuments.forEach(function (document) {
    if (document.uri.scheme === 'android') {
      syncDocument(document);
    }
  });

  setTimeout(async function () {
    const languages = ['go', 'rust'];
    for (const language of languages) {
      const target = vscode.workspace.textDocuments.find(function (document) {
        return document.uri.scheme === 'android' && document.languageId === language;
      });
      if (!target) {
        continue;
      }
      try {
        const symbols = await request('textDocument/documentSymbol', {
          textDocument: { uri: target.uri.toString() }
        }, language);
        console.log('[android-lsp] ' + language + ' symbols: ' + (symbols ? symbols.length : 0));
      } catch (error) {
        console.log('[android-lsp] ' + language + ' symbol check failed: ' + error);
      }
    }
  }, 20000);
}

function deactivate() {}

module.exports = { activate: activate, deactivate: deactivate };
