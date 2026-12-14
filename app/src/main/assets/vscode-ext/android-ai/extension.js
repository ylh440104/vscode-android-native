const NATIVE_ORIGIN = 'https://appassets.androidplatform.net';
const vscode = require('vscode');

let nativePort = 0;
let inlineEnabled = false;
let panel = null;

async function nativeBase() {
  if (nativePort) {
    return 'http://127.0.0.1:' + nativePort;
  }
  const response = await fetch(NATIVE_ORIGIN + '/native/config', { cache: 'no-store' });
  const config = await response.json();
  nativePort = config.port;
  return 'http://127.0.0.1:' + nativePort;
}

async function nativeJson(path, body) {
  const base = await nativeBase();
  const options = body === undefined ? { cache: 'no-store' } : {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(body)
  };
  const response = await fetch(base + path, options);
  const text = await response.text();
  return text ? JSON.parse(text) : {};
}

function buildMessages(userText, contextText) {
  const messages = [];
  messages.push({
    role: 'system',
    content: '你是集成在 VS Code for Android 里的编程助手。回答简洁，代码用 Markdown 代码块。'
  });
  if (contextText) {
    messages.push({ role: 'user', content: '以下是当前文件内容，作为上下文：\n' + contextText });
  }
  messages.push({ role: 'user', content: userText });
  return messages;
}

function contextFromEditor() {
  const editor = vscode.window.activeTextEditor;
  if (!editor) {
    return '';
  }
  const selection = editor.selection;
  if (!selection.isEmpty) {
    return editor.document.getText(selection);
  }
  return editor.document.getText().slice(0, 8000);
}

function chatHtml() {
  return `<!DOCTYPE html>
<html lang="zh">
<head>
<meta charset="utf-8" />
<meta http-equiv="Content-Security-Policy" content="default-src 'none'; style-src 'unsafe-inline'; script-src 'unsafe-inline';" />
<style>
  body { font-family: var(--vscode-font-family); color: var(--vscode-foreground); background: var(--vscode-editor-background); margin: 0; padding: 0; display: flex; flex-direction: column; height: 100vh; }
  #log { flex: 1; overflow-y: auto; padding: 12px; }
  .msg { margin-bottom: 12px; padding: 10px 12px; border-radius: 8px; white-space: pre-wrap; line-height: 1.5; }
  .user { background: var(--vscode-input-background); border: 1px solid var(--vscode-input-border, #444); }
  .assistant { background: var(--vscode-textBlockQuote-background, #1f1f1f); border-left: 3px solid var(--vscode-textLink-foreground, #3794ff); }
  .error { border-left: 3px solid #f33; }
  .meta { font-size: 11px; opacity: 0.6; margin-bottom: 4px; }
  #bar { display: flex; gap: 8px; padding: 10px; border-top: 1px solid var(--vscode-panel-border, #333); }
  textarea { flex: 1; resize: none; height: 60px; background: var(--vscode-input-background); color: var(--vscode-input-foreground); border: 1px solid var(--vscode-input-border, #444); border-radius: 6px; padding: 8px; font-family: inherit; }
  button { background: var(--vscode-button-background); color: var(--vscode-button-foreground); border: none; border-radius: 6px; padding: 8px 14px; cursor: pointer; }
  button.secondary { background: var(--vscode-button-secondaryBackground, #3a3d41); color: var(--vscode-button-secondaryForeground, #fff); }
  #row { display: flex; gap: 8px; padding: 0 10px 10px; }
  label { font-size: 12px; opacity: 0.8; }
</style>
</head>
<body>
<div id="log"></div>
<div id="row">
  <button id="context" class="secondary">带上当前文件</button>
  <button id="clear" class="secondary">清空</button>
  <button id="insert" class="secondary">插入代码</button>
  <button id="settings" class="secondary">设置</button>
</div>
<div id="bar">
  <textarea id="input" placeholder="输入问题，Enter 发送，Shift+Enter 换行"></textarea>
  <button id="send">发送</button>
</div>
<script>
  const vscode = acquireVsCodeApi();
  const log = document.getElementById('log');
  const input = document.getElementById('input');
  let lastAssistant = '';
  let withContext = false;
  let busy = false;

  function add(role, text, isError) {
    const element = document.createElement('div');
    element.className = 'msg ' + (role === 'user' ? 'user' : 'assistant') + (isError ? ' error' : '');
    const meta = document.createElement('div');
    meta.className = 'meta';
    meta.textContent = role === 'user' ? '你' : 'AI';
    element.appendChild(meta);
    element.appendChild(document.createTextNode(text));
    log.appendChild(element);
    log.scrollTop = log.scrollHeight;
    if (role !== 'user' && !isError) {
      lastAssistant = text;
    }
  }

  function send() {
    const text = input.value.trim();
    if (!text || busy) {
      return;
    }
    add('user', text);
    input.value = '';
    busy = true;
    vscode.postMessage({ type: 'send', text: text, withContext: withContext });
  }

  document.getElementById('send').addEventListener('click', send);
  document.getElementById('context').addEventListener('click', function () {
    withContext = !withContext;
    this.textContent = withContext ? '已带上当前文件' : '带上当前文件';
  });
  document.getElementById('clear').addEventListener('click', function () {
    log.innerHTML = '';
    lastAssistant = '';
  });
  document.getElementById('insert').addEventListener('click', function () {
    if (lastAssistant) {
      vscode.postMessage({ type: 'insert', text: lastAssistant });
    }
  });
  document.getElementById('settings').addEventListener('click', function () {
    vscode.postMessage({ type: 'settings' });
  });
  input.addEventListener('keydown', function (event) {
    if (event.key === 'Enter' && !event.shiftKey) {
      event.preventDefault();
      send();
    }
  });
  window.addEventListener('message', function (event) {
    const message = event.data;
    if (message.type === 'reply') {
      busy = false;
      add('assistant', message.content || '(空)');
    } else if (message.type === 'error') {
      busy = false;
      add('assistant', message.error || '请求失败', true);
    } else if (message.type === 'config') {
      const config = message.config || {};
      add('assistant', '模型: ' + (config.model || '未设置') + '\n接口: ' + (config.baseUrl || '未设置') + '\n点击「设置」修改。');
    }
  });
  vscode.postMessage({ type: 'ready' });
</script>
</body>
</html>`;
  return html;
}

async function runChat(panelRef, userText, withContext) {
  const context = withContext ? contextFromEditor() : '';
  try {
    const result = await nativeJson('/native/ai/chat', { messages: buildMessages(userText, context), maxTokens: 1200 });
    if (result && result.ok) {
      panelRef.webview.postMessage({ type: 'reply', content: result.content });
    } else {
      panelRef.webview.postMessage({ type: 'error', error: (result.error || 'unknown') + (result.status ? ' (' + result.status + ')' : '') });
    }
  } catch (error) {
    panelRef.webview.postMessage({ type: 'error', error: String(error) });
  }
}

async function insertText(text) {
  const editor = vscode.window.activeTextEditor;
  if (!editor) {
    vscode.window.showErrorMessage('没有打开的编辑器');
    return;
  }
  const code = text.replace(/^\s*```[a-zA-Z0-9]*\n/, '').replace(/\n```\s*$/, '');
  await editor.edit(function (builder) {
    builder.insert(editor.selection.active, code);
  });
}

async function openSettings() {
  const config = await nativeJson('/native/ai/config');
  const baseUrl = await vscode.window.showInputBox({ prompt: '接口地址（OpenAI 兼容）', value: config.baseUrl || 'https://api.openai.com/v1' });
  if (baseUrl === undefined) {
    return;
  }
  const model = await vscode.window.showInputBox({ prompt: '模型名称', value: config.model || 'gpt-4o-mini' });
  if (model === undefined) {
    return;
  }
  const key = await vscode.window.showInputBox({ prompt: 'API Key', password: true, value: config.key || '' });
  if (key === undefined) {
    return;
  }
  const saved = await nativeJson('/native/ai/config', { baseUrl: baseUrl, model: model, key: key });
  vscode.window.showInformationMessage('已保存：' + (saved.model || model) + ' @ ' + (saved.baseUrl || baseUrl));
}

function createInlineProvider() {
  return {
    provideInlineCompletionItems: async function (document, position, context, token) {
      if (!inlineEnabled) {
        return { items: [] };
      }
      if (token && token.isCancellationRequested) {
        return { items: [] };
      }
      const offset = document.offsetAt(position);
      const text = document.getText();
      const prefix = text.slice(Math.max(0, offset - 1500), offset);
      const suffix = text.slice(offset, Math.min(text.length, offset + 300));
      try {
        const result = await nativeJson('/native/ai/chat', {
          messages: [
            { role: 'system', content: '你是代码补全引擎。只输出要插入的代码，不要解释，不要 Markdown 代码块。' },
            { role: 'user', content: '文件: ' + document.fileName + '\n前缀:\n' + prefix + '\n后缀:\n' + suffix }
          ],
          maxTokens: 128
        });
        if (!result || !result.ok) {
          return { items: [] };
        }
        let completion = String(result.content || '')
          .replace(/^\s*```[a-zA-Z0-9]*\n/, '')
          .replace(/\n```\s*$/, '');
        if (!completion || completion.startsWith(suffix.slice(0, 20))) {
          return { items: [] };
        }
        return { items: [new vscode.InlineCompletionItem(completion, new vscode.Range(position, position))] };
      } catch (error) {
        return { items: [] };
      }
    }
  };
}

function activate(context) {
  inlineEnabled = Boolean(context.globalState.get('androidAi.inlineEnabled', false));

  context.subscriptions.push(vscode.commands.registerCommand('androidAi.open', function () {
    if (panel) {
      panel.reveal();
      return;
    }
    panel = vscode.window.createWebviewPanel('androidAi', 'AI 助手', vscode.ViewColumn.Beside, {
      enableScripts: true,
      retainContextWhenHidden: true
    });
    panel.webview.html = chatHtml();
    panel.webview.onDidReceiveMessage(async function (message) {
      if (message.type === 'ready') {
        const config = await nativeJson('/native/ai/config');
        panel.webview.postMessage({ type: 'config', config: config });
      } else if (message.type === 'send') {
        await runChat(panel, message.text, Boolean(message.withContext));
      } else if (message.type === 'insert') {
        await insertText(message.text || '');
      } else if (message.type === 'settings') {
        await openSettings();
      }
    });
    panel.onDidDispose(function () {
      panel = null;
    });
  }));

  context.subscriptions.push(vscode.commands.registerCommand('androidAi.settings', openSettings));

  context.subscriptions.push(vscode.commands.registerCommand('androidAi.inlineToggle', async function () {
    inlineEnabled = !inlineEnabled;
    await context.globalState.update('androidAi.inlineEnabled', inlineEnabled);
    vscode.window.showInformationMessage('行内补全已' + (inlineEnabled ? '开启' : '关闭'));
  }));

  context.subscriptions.push(vscode.commands.registerCommand('androidAi.explainSelection', async function () {
    const editor = vscode.window.activeTextEditor;
    if (!editor) {
      vscode.window.showErrorMessage('没有打开的编辑器');
      return;
    }
    const selection = editor.selection.isEmpty ? undefined : editor.selection;
    const code = selection ? editor.document.getText(selection) : editor.document.getText().slice(0, 4000);
    await vscode.commands.executeCommand('androidAi.open');
    setTimeout(function () {
      if (panel) {
        panel.webview.postMessage({ type: 'reply', content: '请解释以下代码：' });
      }
    }, 300);
    if (panel) {
      runChat(panel, '解释这段代码，并指出潜在问题：\n' + code, false);
    }
  }));

  context.subscriptions.push(vscode.languages.registerInlineCompletionItemProvider({ pattern: '**' }, createInlineProvider()));
}

function deactivate() {}

module.exports = { activate: activate, deactivate: deactivate };
