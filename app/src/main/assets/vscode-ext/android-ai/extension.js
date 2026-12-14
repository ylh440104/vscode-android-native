const NATIVE_ORIGIN = 'https://appassets.androidplatform.net';
const vscode = require('vscode');

let nativePort = 0;
let inlineEnabled = false;
let panel = null;
let history = [];

const TOOLS = [
  {
    type: 'function',
    function: {
      name: 'read_file',
      description: '读取工作区内的文本文件',
      parameters: {
        type: 'object',
        properties: { path: { type: 'string', description: '相对工作区的路径，例如 src/main.rs' } },
        required: ['path']
      }
    }
  },
  {
    type: 'function',
    function: {
      name: 'write_file',
      description: '写入或覆盖工作区内的文件',
      parameters: {
        type: 'object',
        properties: {
          path: { type: 'string', description: '相对工作区的路径' },
          content: { type: 'string', description: '完整文件内容' }
        },
        required: ['path', 'content']
      }
    }
  },
  {
    type: 'function',
    function: {
      name: 'list_dir',
      description: '列出目录内容',
      parameters: {
        type: 'object',
        properties: { path: { type: 'string', description: '目录路径，根目录用 /' } },
        required: ['path']
      }
    }
  },
  {
    type: 'function',
    function: {
      name: 'search',
      description: '在工作区搜索文本',
      parameters: {
        type: 'object',
        properties: {
          query: { type: 'string', description: '要搜索的文本或正则' },
          regex: { type: 'boolean', description: '是否为正则' }
        },
        required: ['query']
      }
    }
  },
  {
    type: 'function',
    function: {
      name: 'shell',
      description: '在原生 shell 里执行命令（工作区为当前目录）',
      parameters: {
        type: 'object',
        properties: { command: { type: 'string', description: '要执行的命令' } },
        required: ['command']
      }
    }
  },
  {
    type: 'function',
    function: {
      name: 'git_status',
      description: '查看 git 工作区状态',
      parameters: { type: 'object', properties: {} }
    }
  },
  {
    type: 'function',
    function: {
      name: 'git_diff',
      description: '查看文件差异',
      parameters: {
        type: 'object',
        properties: { path: { type: 'string', description: '文件路径，留空看全部' } }
      }
    }
  },
  {
    type: 'function',
    function: {
      name: 'git_log',
      description: '查看提交历史',
      parameters: {
        type: 'object',
        properties: { limit: { type: 'number', description: '数量，默认 5' } }
      }
    }
  }
];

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

async function nativeText(path, body) {
  const base = await nativeBase();
  const options = body === undefined ? { cache: 'no-store' } : { method: 'POST', body: body };
  const response = await fetch(base + path, options);
  return response.text();
}

async function approve(name, args) {
  const detail = name === 'shell' ? args.command : (args.path || '');
  const answer = await vscode.window.showWarningMessage('AI 请求执行 ' + name + ': ' + detail, { modal: true }, '允许', '拒绝');
  return answer === '允许';
}

async function execTool(name, args) {
  try {
    if (name === 'read_file') {
      const text = await nativeText('/native/fs/read?path=' + encodeURIComponent('/' + String(args.path || '').replace(/^\//, '')));
      return text.slice(0, 20000);
    }
    if (name === 'write_file') {
      if (!(await approve(name, args))) {
        return '用户拒绝写入';
      }
      await nativeText('/native/fs/write?path=' + encodeURIComponent('/' + String(args.path || '').replace(/^\//, '')), String(args.content || ''));
      return '已写入 ' + args.path;
    }
    if (name === 'list_dir') {
      const result = await nativeJson('/native/fs/list?path=' + encodeURIComponent(args.path || '/'));
      const entries = result.entries || [];
      return entries.map(function (entry) { return (entry.isDirectory ? '[D] ' : '[F] ') + entry.name; }).join('\n');
    }
    if (name === 'search') {
      const result = await nativeJson('/native/fs/search?query=' + encodeURIComponent(args.query || '') + '&regex=' + (args.regex ? 'true' : 'false'));
      const matches = result.matches || [];
      return matches.map(function (match) { return match.path + ':' + (match.line + 1) + ': ' + match.text; }).join('\n') || '无匹配';
    }
    if (name === 'shell') {
      if (!(await approve(name, args))) {
        return '用户拒绝执行命令';
      }
      return await nativeText('/native/term/exec?cmd=' + encodeURIComponent(args.command || ''));
    }
    if (name === 'git_status') {
      return JSON.stringify(await nativeJson('/native/git/status'));
    }
    if (name === 'git_diff') {
      return (await nativeText('/native/git/diff?path=' + encodeURIComponent(args.path || ''))).slice(0, 12000);
    }
    if (name === 'git_log') {
      const limit = Number(args.limit) || 5;
      const result = await nativeJson('/native/git/log?limit=' + limit);
      return JSON.stringify(result.commits || []);
    }
    return '未知工具 ' + name;
  } catch (error) {
    return '工具执行失败: ' + error;
  }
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

function systemPrompt() {
  return '你是运行在 VS Code for Android 内的编程 Agent。你可以使用工具读写工作区文件、搜索、执行 shell 命令和查看 git 状态。' +
    '工作区根目录是 /，路径都相对它。执行危险操作前会请求用户确认。回答用中文，简洁，代码用 Markdown 代码块。';
}

async function agentRun(panelRef, userText, withContext) {
  if (withContext) {
    const context = contextFromEditor();
    if (context) {
      userText = '当前文件内容作为上下文：\n' + context + '\n\n' + userText;
    }
  }
  history.push({ role: 'user', content: userText });
  for (let step = 0; step < 8; step++) {
    const messages = [{ role: 'system', content: systemPrompt() }].concat(history);
    let result;
    try {
      result = await nativeJson('/native/ai/chat', { messages: messages, tools: TOOLS, maxTokens: 1500 });
    } catch (error) {
      panelRef.webview.postMessage({ type: 'error', error: String(error) });
      return;
    }
    if (!result || !result.ok) {
      panelRef.webview.postMessage({
        type: 'error',
        error: (result && (result.error || result.status)) || '请求失败'
      });
      return;
    }
    const calls = result.toolCalls || [];
    if (calls.length === 0) {
      history.push({ role: 'assistant', content: result.content || '' });
      panelRef.webview.postMessage({ type: 'reply', content: result.content || '(空)' });
      return;
    }
    history.push({
      role: 'assistant',
      content: result.content || '',
      tool_calls: calls.map(function (call) {
        return { id: call.id, type: 'function', function: { name: call.name, arguments: call.arguments } };
      })
    });
    for (const call of calls) {
      let args = {};
      try {
        args = JSON.parse(call.arguments || '{}');
      } catch (error) {
        args = {};
      }
      panelRef.webview.postMessage({ type: 'status', text: '调用 ' + call.name + ' ' + (call.arguments || '') });
      const output = await execTool(call.name, args);
      panelRef.webview.postMessage({ type: 'status', text: '结果: ' + String(output).slice(0, 400) });
      history.push({ role: 'tool', tool_call_id: call.id, content: String(output).slice(0, 8000) });
    }
  }
  panelRef.webview.postMessage({ type: 'error', error: '达到最大工具调用轮数' });
}

function chatHtml() {
  return `<!DOCTYPE html>
<html lang="zh">
<head>
<meta charset="utf-8" />
<meta http-equiv="Content-Security-Policy" content="default-src 'none'; style-src 'unsafe-inline'; script-src 'unsafe-inline';" />
<style>
  html, body { height: 100%; }
  body { font-family: var(--vscode-font-family); color: var(--vscode-foreground); background: var(--vscode-editor-background); margin: 0; display: flex; flex-direction: column; height: 100%; overflow: hidden; }
  #log { flex: 1 1 auto; min-height: 0; overflow-y: auto; padding: 12px; }
  .msg { margin-bottom: 12px; padding: 10px 12px; border-radius: 8px; white-space: pre-wrap; line-height: 1.5; }
  .user { background: var(--vscode-input-background); }
  .assistant { background: var(--vscode-textBlockQuote-background, #1f1f1f); border-left: 3px solid var(--vscode-textLink-foreground, #3794ff); }
  .error { border-left-color: #f33; }
  .status { font-size: 12px; opacity: 0.7; margin: 4px 0 8px; padding-left: 8px; border-left: 2px solid #555; }
  .meta { font-size: 11px; opacity: 0.6; margin-bottom: 4px; }
  #row { display: flex; gap: 8px; padding: 0 10px 8px; }
  #bar { display: flex; gap: 8px; padding: 10px; border-top: 1px solid var(--vscode-panel-border, #333); }
  textarea { flex: 1; resize: none; height: 64px; background: var(--vscode-input-background); color: var(--vscode-input-foreground); border: 1px solid var(--vscode-input-border, #444); border-radius: 6px; padding: 8px; }
  button { background: var(--vscode-button-background); color: var(--vscode-button-foreground); border: none; border-radius: 6px; padding: 8px 14px; cursor: pointer; }
  button.secondary { background: var(--vscode-button-secondaryBackground, #3a3d41); color: var(--vscode-button-secondaryForeground, #fff); }
</style>
</head>
<body>
<div id="log"></div>
<div id="row">
  <button id="context" class="secondary">带上当前文件</button>
  <button id="clear" class="secondary">清空</button>
  <button id="insert" class="secondary">插入代码</button>
  <button id="models" class="secondary">模型</button>
  <button id="importModel" class="secondary">导入模型</button>
</div>
<div id="bar">
  <textarea id="input" placeholder="输入任务，Enter 发送，Shift+Enter 换行"></textarea>
  <button id="send">发送</button>
</div>
<script>
  const vscode = acquireVsCodeApi();
  console.log('[android-ai] chat panel loaded');
  const log = document.getElementById('log');
  const input = document.getElementById('input');
  let lastAssistant = '';
  let withContext = false;
  let busy = false;

  function add(kind, text, extra) {
    const element = document.createElement('div');
    element.className = 'msg ' + kind + (extra || '');
    if (kind === 'status') {
      element.textContent = text;
    } else {
      const meta = document.createElement('div');
      meta.className = 'meta';
      meta.textContent = kind === 'user' ? '你' : 'AI';
      element.appendChild(meta);
      element.appendChild(document.createTextNode(text));
    }
    log.appendChild(element);
    log.scrollTop = log.scrollHeight;
    if (kind === 'assistant' && !extra) {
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
    vscode.postMessage({ type: 'clear' });
  });
  document.getElementById('insert').addEventListener('click', function () {
    if (lastAssistant) {
      vscode.postMessage({ type: 'insert', text: lastAssistant });
    }
  });
  document.getElementById('models').addEventListener('click', function () {
    vscode.postMessage({ type: 'settings' });
  });
  document.getElementById('importModel').addEventListener('click', function () {
    vscode.postMessage({ type: 'importFile' });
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
      add('assistant', message.error || '请求失败', ' error');
    } else if (message.type === 'status') {
      add('status', message.text);
    } else if (message.type === 'config') {
      const config = message.config || {};
      add('status', '模型: ' + (config.model || '未设置') + '  接口: ' + (config.baseUrl || '未设置') + '  协议: ' + (config.provider || 'openai'));
    }
  });
  vscode.postMessage({ type: 'ready' });
</script>
</body>
</html>`;
}

async function openSettings() {
  const config = await nativeJson('/native/ai/config');
  const provider = await vscode.window.showQuickPick(['openai', 'anthropic'], { placeHolder: '接口协议（当前 ' + (config.provider || 'openai') + '）' });
  if (!provider) {
    return;
  }
  const baseUrl = await vscode.window.showInputBox({
    prompt: '接口地址',
    value: config.baseUrl || (provider === 'anthropic' ? 'https://api.anthropic.com/v1' : 'https://api.openai.com/v1')
  });
  if (baseUrl === undefined) {
    return;
  }
  const model = await vscode.window.showInputBox({
    prompt: '模型名称',
    value: config.model || (provider === 'anthropic' ? 'claude-3-5-sonnet-latest' : 'gpt-4o-mini')
  });
  if (model === undefined) {
    return;
  }
  const key = await vscode.window.showInputBox({ prompt: 'API Key', password: true, value: config.key || '' });
  if (key === undefined) {
    return;
  }
  const saved = await nativeJson('/native/ai/config', { provider: provider, baseUrl: baseUrl, model: model, key: key });
  vscode.window.showInformationMessage('已保存：' + (saved.model || model) + ' @ ' + (saved.baseUrl || baseUrl));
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

function createInlineProvider() {
  return {
    provideInlineCompletionItems: async function (document, position, context, token) {
      if (!inlineEnabled || (token && token.isCancellationRequested)) {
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
        const completion = String(result.content || '')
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

let modelsPanel = null;
let aiStatusBar = null;

async function importFromFile(panelRef) {
  const picked = await vscode.window.showOpenDialog({
    canSelectMany: false,
    openLabel: '导入模型',
    filters: { JSON: ['json'] }
  });
  if (!picked || picked.length === 0) {
    return;
  }
  let text = '';
  try {
    const bytes = await vscode.workspace.fs.readFile(picked[0]);
    text = Buffer.from(bytes).toString('utf8');
  } catch (error) {
    try {
      const response = await fetch(picked[0].toString(true), { cache: 'no-store' });
      text = await response.text();
    } catch (fallback) {
      vscode.window.showErrorMessage('读取文件失败: ' + fallback);
      return;
    }
  }
  const result = await nativeJson('/native/ai/providers', { action: 'import', text: text });
  const count = result && result.providers ? result.providers.length : 0;
  vscode.window.showInformationMessage('已导入模型，共 ' + count + ' 个配置');
  if (panelRef) {
    panelRef.webview.postMessage({ type: 'providers', data: result });
  }
}



async function openModelsPanel(extensionUri) {
  if (modelsPanel) {
    modelsPanel.reveal();
    return;
  }
  const base = String(extensionUri).replace(/\/$/, "");
  let html = "";
  try {
    const response = await fetch(base + "/panel.html", { cache: "no-store" });
    html = await response.text();
  } catch (error) {
    vscode.window.showErrorMessage("无法加载模型面板: " + error);
    return;
  }
  modelsPanel = vscode.window.createWebviewPanel("androidAiModels", "模型管理", vscode.ViewColumn.Active, {
    enableScripts: true,
    retainContextWhenHidden: true
  });
  modelsPanel.webview.html = html;
  modelsPanel.webview.onDidReceiveMessage(async function (message) {
    if (message.type === "ready") {
      const data = await nativeJson("/native/ai/providers");
      modelsPanel.webview.postMessage({ type: "providers", data: data });
    } else if (message.type === "save") {
      const data = await nativeJson("/native/ai/providers", { action: "save", provider: message.provider });
      modelsPanel.webview.postMessage({ type: "providers", data: data });
      modelsPanel.webview.postMessage({ type: "notice", text: "已保存" });
    } else if (message.type === "delete") {
      const data = await nativeJson("/native/ai/providers", { action: "delete", id: message.id });
      modelsPanel.webview.postMessage({ type: "providers", data: data });
    } else if (message.type === "activate") {
      const data = await nativeJson("/native/ai/providers", { action: "activate", id: message.id });
      modelsPanel.webview.postMessage({ type: "providers", data: data });
    } else if (message.type === "test") {
      const result = await nativeJson("/native/ai/test", { id: message.id });
      modelsPanel.webview.postMessage({ type: "tested", ok: Boolean(result && result.ok), error: result && result.error });
      const data = await nativeJson("/native/ai/providers");
      modelsPanel.webview.postMessage({ type: "providers", data: data });
    } else if (message.type === "import") {
      const data = await nativeJson("/native/ai/providers", { action: "import", text: message.text });
      modelsPanel.webview.postMessage({ type: "providers", data: data });
      modelsPanel.webview.postMessage({ type: "notice", text: "导入完成" });
    } else if (message.type === "importFile") {
      await importFromFile(modelsPanel);
    }
  });
  modelsPanel.onDidDispose(function () {
    modelsPanel = null;
  });
}

let modelTreeView = null;

const modelTree = {
  emitter: new vscode.EventEmitter(),
  get onDidChangeTreeData() {
    return this.emitter.event;
  },
  getChildren: async function (element) {
    if (element) {
      return [];
    }
    let data = { providers: [], activeId: "" };
    try {
      data = await nativeJson("/native/ai/providers");
    } catch (error) {
      data = { providers: [], activeId: "" };
    }
    const providers = (data && data.providers) || [];
    const actions = [
      { kind: "action", label: "新建模型", command: "androidAi.newModel", icon: "add" },
      { kind: "action", label: "导入模型文件", command: "androidAi.importModelFile", icon: "cloud-download" },
      { kind: "action", label: "打开 AI 助手", command: "androidAi.focusChat", icon: "comment-discussion" },
      { kind: "action", label: "刷新", command: "androidAi.refreshModels", icon: "refresh" }
    ];
    const items = providers.map(function (provider) {
      return {
        kind: "provider",
        id: provider.id,
        label: provider.name || provider.type || "模型",
        description: (provider.type || "") + " / " + (provider.modelName || "") + " / " + ((provider.keyPool || []).length) + " key",
        active: data.activeId === provider.id,
        endpoint: provider.apiEndpoint || ""
      };
    });
    return actions.concat(items);
  },
  getTreeItem: function (element) {
    if (element.kind === "action") {
      const item = new vscode.TreeItem(element.label, vscode.TreeItemCollapsibleState.None);
      item.command = { command: element.command, title: element.label };
      item.iconPath = new vscode.ThemeIcon(element.icon);
      return item;
    }
    const item = new vscode.TreeItem(element.label, vscode.TreeItemCollapsibleState.None);
    item.description = element.description + (element.active ? "  当前" : "");
    item.tooltip = element.endpoint;
    item.id = element.id;
    item.contextValue = "androidAiProvider";
    item.iconPath = new vscode.ThemeIcon(element.active ? "check" : "server-process");
    item.command = { command: "androidAi.useProvider", title: "设为当前", arguments: [element.id] };
    return item;
  }
};

async function refreshModelTree() {
  modelTree.emitter.fire();
}

async function providerById(id) {
  const data = await nativeJson("/native/ai/providers");
  const providers = (data && data.providers) || [];
  for (const provider of providers) {
    if (provider.id === id) {
      return provider;
    }
  }
  return null;
}

async function editProviderFlow(existing) {
  const typeLabels = [
    ["OPENAI", "OpenAI"], ["OPENAI_GENERIC", "OpenAI 兼容"], ["OPENAI_RESPONSES", "OpenAI Responses"],
    ["OPENAI_RESPONSES_GENERIC", "Responses 兼容"], ["DEEPSEEK", "DeepSeek"], ["MOONSHOT", "Kimi"],
    ["ZHIPU", "智谱 GLM"], ["ALIYUN", "阿里云通义"], ["SILICONFLOW", "硅基流动"], ["OPENROUTER", "OpenRouter"],
    ["MISTRAL", "Mistral"], ["XAI", "xAI Grok"], ["NVIDIA", "NVIDIA NIM"], ["MINIMAX", "MiniMax"],
    ["DOUBAO", "豆包"], ["ANTHROPIC", "Anthropic"], ["ANTHROPIC_GENERIC", "Anthropic 兼容"],
    ["GOOGLE", "Google Gemini"], ["GEMINI_GENERIC", "Gemini 兼容"], ["OLLAMA", "Ollama 本地"],
    ["LMSTUDIO", "LM Studio 本地"], ["OTHER", "其他"]
  ];
  const options = typeLabels.map(function (pair) { return { label: pair[1], type: pair[0] }; });
  const current = existing && existing.type;
  const pickedType = await vscode.window.showQuickPick(options, { placeHolder: "供应商类型" });
  if (!pickedType) {
    return;
  }
  const name = await vscode.window.showInputBox({ prompt: "名称", value: (existing && existing.name) || pickedType.label });
  if (name === undefined) {
    return;
  }
  const endpoint = await vscode.window.showInputBox({ prompt: "接口地址（留空用默认）", value: (existing && existing.apiEndpoint) || "" });
  if (endpoint === undefined) {
    return;
  }
  const model = await vscode.window.showInputBox({ prompt: "模型名称（多个用逗号分隔）", value: (existing && existing.modelName) || "" });
  if (model === undefined) {
    return;
  }
  const currentKeys = existing ? (existing.keyPool || []).map(function (entry) { return (entry.name ? entry.name + "=" : "") + entry.key; }).join(",") : "";
  const keys = await vscode.window.showInputBox({ prompt: "API Key，多个用逗号分隔，可写 名称=key", value: currentKeys });
  if (keys === undefined) {
    return;
  }
  const pool = keys.split(",").map(function (part) { return part.trim(); }).filter(function (part) { return part.length > 0; }).map(function (part) {
    const eq = part.indexOf("=");
    const label = eq > 0 ? part.slice(0, eq).trim() : "";
    const key = eq > 0 ? part.slice(eq + 1).trim() : part;
    return { id: "k_" + Math.random().toString(36).slice(2, 10), key: key, name: label, isEnabled: true, availabilityStatus: "UNTESTED", usageCount: 0, lastUsed: 0, errorCount: 0 };
  });
  const provider = {
    id: (existing && existing.id) || "",
    name: name,
    type: pickedType.type,
    apiEndpoint: endpoint,
    modelName: model,
    keyPool: pool,
    keyRotationMode: (existing && existing.keyRotationMode) || "ROUND_ROBIN",
    customHeaders: (existing && existing.customHeaders) || {},
    parameters: (existing && existing.parameters) || { maxTokens: 4096, temperature: 1, topP: 1, topK: 0, presencePenalty: 0, frequencyPenalty: 0, repetitionPenalty: 1 },
    enableToolCall: existing ? existing.enableToolCall !== false : true
  };
  await nativeJson("/native/ai/providers", { action: "save", provider: provider });
  vscode.window.showInformationMessage("已保存模型 " + name);
  await refreshModelTree();
}

class ModelFormViewProvider {
  constructor(extensionUri) {
    this.extensionUri = extensionUri;
  }

  resolveWebviewView(view) {
    this.view = view;
    view.webview.options = { enableScripts: true };
    const base = String(this.extensionUri).replace(/\/$/, "");
    fetch(base + "/panel.html", { cache: "no-store" })
      .then(function (response) { return response.text(); })
      .then(function (html) {
        view.webview.html = html;
      })
      .catch(function (error) {
        view.webview.html = "<html><body><p>加载失败: " + error + "</p></body></html>";
      });
    view.webview.onDidReceiveMessage(async function (message) {
      if (message.type === "ready") {
        const data = await nativeJson("/native/ai/providers");
        view.webview.postMessage({ type: "providers", data: data });
      } else if (message.type === "save") {
        const data = await nativeJson("/native/ai/providers", { action: "save", provider: message.provider });
        view.webview.postMessage({ type: "providers", data: data });
        view.webview.postMessage({ type: "notice", text: "已保存" });
        await refreshModelTree();
      } else if (message.type === "delete") {
        const data = await nativeJson("/native/ai/providers", { action: "delete", id: message.id });
        view.webview.postMessage({ type: "providers", data: data });
        await refreshModelTree();
      } else if (message.type === "activate") {
        const data = await nativeJson("/native/ai/providers", { action: "activate", id: message.id });
        view.webview.postMessage({ type: "providers", data: data });
        await refreshModelTree();
      } else if (message.type === "test") {
        const result = await nativeJson("/native/ai/test", { id: message.id });
        view.webview.postMessage({ type: "tested", ok: Boolean(result && result.ok), error: result && result.error });
        const data = await nativeJson("/native/ai/providers");
        view.webview.postMessage({ type: "providers", data: data });
      } else if (message.type === "import") {
        const data = await nativeJson("/native/ai/providers", { action: "import", text: message.text });
        view.webview.postMessage({ type: "providers", data: data });
        view.webview.postMessage({ type: "notice", text: "导入完成" });
        await refreshModelTree();
      } else if (message.type === "importFile") {
        await importFromFile(null);
        const data = await nativeJson("/native/ai/providers");
        view.webview.postMessage({ type: "providers", data: data });
        await refreshModelTree();
      }
    });
  }
}

class ChatViewProvider {
  resolveWebviewView(view) {
    this.view = view;
    view.webview.options = { enableScripts: true };
    view.webview.html = chatHtml();
    view.webview.onDidReceiveMessage(async function (message) {
      if (message.type === "ready") {
        const config = await nativeJson("/native/ai/config");
        view.webview.postMessage({ type: "config", config: config });
      } else if (message.type === "send") {
        await agentRun(view, message.text, Boolean(message.withContext));
      } else if (message.type === "clear") {
        history = [];
      } else if (message.type === "insert") {
        await insertText(message.text || "");
      } else if (message.type === "settings") {
        await vscode.commands.executeCommand("androidAi.form.focus");
      } else if (message.type === "importFile") {
        await importFromFile(view);
      }
    });
  }
}

function activate(context) {
  inlineEnabled = Boolean(context.globalState.get('androidAi.inlineEnabled', false));
  aiStatusBar = vscode.window.createStatusBarItem(vscode.StatusBarAlignment.Right, 120);
  aiStatusBar.text = '$(sparkle) AI';
  aiStatusBar.tooltip = '打开 AI 模型管理';
  aiStatusBar.command = 'androidAi.focusChat';
  aiStatusBar.show();
  setTimeout(function () { vscode.commands.executeCommand('androidAi.openPanel'); }, 10000);
  context.subscriptions.push(aiStatusBar);

  context.subscriptions.push(vscode.commands.registerCommand('androidAi.open', function () {
    return vscode.commands.executeCommand('androidAi.chat.focus');
  }));
  context.subscriptions.push(vscode.commands.registerCommand('androidAi.openPanel', function () {
    if (panel) {
      panel.reveal();
      return;
    }
    panel = vscode.window.createWebviewPanel('androidAi', 'AI 助手', vscode.ViewColumn.Active, {
      enableScripts: true,
      retainContextWhenHidden: true
    });
    panel.webview.html = chatHtml();
    panel.webview.onDidReceiveMessage(async function (message) {
      if (message.type === 'ready') {
        const config = await nativeJson('/native/ai/config');
        panel.webview.postMessage({ type: 'config', config: config });
      } else if (message.type === 'send') {
        await agentRun(panel, message.text, Boolean(message.withContext));
      } else if (message.type === 'clear') {
        history = [];
      } else if (message.type === 'importFile') {
        await importFromFile(panel);
      } else if (message.type === 'insert') {
        await insertText(message.text || '');
      } else if (message.type === 'settings') {
        await openModelsPanel(context.extensionUri);
      }
    });
    panel.onDidDispose(function () {
      panel = null;
    });
  }));

  context.subscriptions.push(vscode.commands.registerCommand('androidAi.models', function () {
    return vscode.commands.executeCommand('androidAi.models.focus');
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
    if (panel) {
      await agentRun(panel, '解释这段代码，并指出潜在问题：\n' + code, false);
    }
  }));

  context.subscriptions.push(vscode.window.registerWebviewViewProvider("androidAi.form", new ModelFormViewProvider(context.extensionUri)));
  context.subscriptions.push(vscode.window.registerWebviewViewProvider("androidAi.chat", new ChatViewProvider()));

  modelTreeView = vscode.window.createTreeView("androidAi.models", {
    treeDataProvider: modelTree,
    showCollapseAll: false
  });
  context.subscriptions.push(modelTreeView);
  context.subscriptions.push(vscode.commands.registerCommand("androidAi.refreshModels", refreshModelTree));
  context.subscriptions.push(vscode.commands.registerCommand("androidAi.newModel", function () {
    return vscode.commands.executeCommand("androidAi.form.focus");
  }));
  context.subscriptions.push(vscode.commands.registerCommand("androidAi.editModel", async function (element) {
    const id = element && element.id ? element.id : "";
    const provider = id ? await providerById(id) : null;
    return editProviderFlow(provider);
  }));
  context.subscriptions.push(vscode.commands.registerCommand("androidAi.testModel", async function (element) {
    const id = element && element.id ? element.id : "";
    const result = await nativeJson("/native/ai/test", { id: id });
    if (result && result.ok) {
      vscode.window.showInformationMessage("连接成功: " + String(result.content || "").slice(0, 80));
    } else {
      vscode.window.showErrorMessage("连接失败: " + ((result && (result.error || result.status)) || "unknown"));
    }
    await refreshModelTree();
  }));
  context.subscriptions.push(vscode.commands.registerCommand("androidAi.deleteModel", async function (element) {
    const id = element && element.id ? element.id : "";
    if (!id) {
      return;
    }
    const answer = await vscode.window.showWarningMessage("删除模型 " + (element.label || "") + "?", { modal: true }, "删除");
    if (answer !== "删除") {
      return;
    }
    await nativeJson("/native/ai/providers", { action: "delete", id: id });
    await refreshModelTree();
  }));
  context.subscriptions.push(vscode.commands.registerCommand("androidAi.useProvider", async function (element) {
    const id = typeof element === "string" ? element : (element && element.id ? element.id : "");
    if (!id) {
      return;
    }
    await nativeJson("/native/ai/providers", { action: "activate", id: id });
    vscode.window.showInformationMessage("已切换到该模型");
    await refreshModelTree();
  }));
  context.subscriptions.push(vscode.commands.registerCommand("androidAi.importModelFile", async function () {
    await importFromFile(null);
    await refreshModelTree();
  }));
  context.subscriptions.push(vscode.commands.registerCommand("androidAi.focusChat", function () {
    return vscode.commands.executeCommand("androidAi.chat.focus");
  }));
  context.subscriptions.push(vscode.commands.registerCommand("androidAi.focusModels", function () {
    return vscode.commands.executeCommand("androidAi.models.focus");
  }));

  context.subscriptions.push(vscode.languages.registerInlineCompletionItemProvider({ pattern: '**' }, createInlineProvider()));
}

function deactivate() {}

module.exports = { activate: activate, deactivate: deactivate };