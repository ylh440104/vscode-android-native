const NATIVE_ORIGIN = 'https://appassets.androidplatform.net';
const vscode = require('vscode');

let nativeConfig = null;

async function nativeBase() {
  if (nativeConfig) {
    return 'http://127.0.0.1:' + nativeConfig.port;
  }
  const response = await fetch(NATIVE_ORIGIN + '/native/config', { cache: 'no-store' });
  nativeConfig = await response.json();
  return 'http://127.0.0.1:' + nativeConfig.port;
}

async function listInstalled() {
  const base = await nativeBase();
  const response = await fetch(base + '/native/ext/list', { cache: 'no-store' });
  const data = await response.json();
  return data.items || [];
}

async function listAvailable() {
  const base = await nativeBase();
  const response = await fetch(base + '/native/ext/available', { cache: 'no-store' });
  const data = await response.json();
  return data.items || [];
}

async function requestImport() {
  const base = await nativeBase();
  await fetch(base + '/native/ext/import', { method: 'POST' });
}

async function downloadExtension(id) {
  const base = await nativeBase();
  const response = await fetch(base + '/native/ext/download?id=' + encodeURIComponent(id), { method: 'POST' });
  return response.json();
}

async function removeExtension(id) {
  const base = await nativeBase();
  await fetch(base + '/native/ext/remove?id=' + encodeURIComponent(id), { method: 'POST' });
}

const MARKET = 'https://marketplace.visualstudio.com/_apis/public/gallery';

const MARKET_HEADERS = {
  'X-Market-Client-Id': 'VSCode 1.150.0',
  'User-Agent': 'VSCode 1.150.0 (Code)'
};

async function marketQuery(body) {
  const response = await fetch(MARKET + '/extensionquery', {
    method: 'POST',
    headers: Object.assign({
      'Content-Type': 'application/json',
      'Accept': 'application/json;api-version=3.0-preview.1'
    }, MARKET_HEADERS),
    body: JSON.stringify(body)
  });
  if (!response.ok) {
    throw new Error('marketplace status ' + response.status);
  }
  return response.json();
}

function marketBody(searchText) {
  const criteria = [{ filterType: 8, value: 'Microsoft.VisualStudio.Code' }];
  if (searchText) {
    criteria.push({ filterType: 10, value: searchText });
  }
  return {
    filters: [{
      criteria: criteria,
      pageNumber: 1,
      pageSize: 25,
      sortBy: 4,
      sortOrder: 0
    }],
    assetTypes: [],
    flags: 950
  };
}

function marketExtensions(result) {
  const container = result && result.results && result.results[0];
  const items = container && container.extensions ? container.extensions : [];
  return items.map(function (item) {
    const publisher = item.publisher && item.publisher.publisherName
      ? item.publisher.publisherName
      : String(item.publisher || '');
    const version = item.versions && item.versions[0] ? item.versions[0].version : '';
    const statistics = item.statistics || [];
    let installs = 0;
    for (const stat of statistics) {
      if (stat.statisticName === 'install') {
        installs = stat.value;
      }
    }
    return {
      publisher: publisher,
      name: item.extensionName,
      displayName: item.displayName,
      description: item.shortDescription,
      version: version,
      downloads: installs
    };
  });
}

async function storeSearch(query) {
  const result = await marketQuery(marketBody(query));
  return marketExtensions(result);
}

async function storeInstall(publisher, name, version) {
  const base = await nativeBase();
  const vsixUrl = MARKET + '/publishers/' + encodeURIComponent(publisher) +
    '/vsextensions/' + encodeURIComponent(name) + '/' + encodeURIComponent(version) + '/vspackage';
  const response = await fetch(vsixUrl, { headers: MARKET_HEADERS });
  if (!response.ok) {
    throw new Error('download status ' + response.status);
  }
  const buffer = await response.arrayBuffer();
  if (!buffer.byteLength) {
    throw new Error('empty package');
  }
  const upload = base + '/native/store/upload?publisher=' + encodeURIComponent(publisher) +
    '&name=' + encodeURIComponent(name) + '&version=' + encodeURIComponent(version);
  const stored = await fetch(upload, { method: 'POST', body: buffer });
  return stored.json();
}

async function storeList() {
  const base = await nativeBase();
  const response = await fetch(base + '/native/store/list', { cache: 'no-store' });
  const data = await response.json();
  return data.items || [];
}

async function storeRemove(id) {
  const base = await nativeBase();
  await fetch(base + '/native/store/remove?id=' + encodeURIComponent(id), { method: 'POST' });
}

function escapeHtml(value) {
  return String(value == null ? '' : value)
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;');
}

function nonce() {
  let text = '';
  const alphabet = 'ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789';
  for (let index = 0; index < 32; index++) {
    text += alphabet.charAt(Math.floor(Math.random() * alphabet.length));
  }
  return text;
}

function installedRows(items) {
  return items.map(function (item) {
    const languages = (item.languages || []).join(', ');
    return '<div class="row">' +
      '<div class="meta"><div class="name">' + escapeHtml(item.name || item.id) + '</div>' +
      '<div class="sub">' + escapeHtml(item.id) + ' · ' + escapeHtml(item.version || '') +
      (languages ? ' · ' + escapeHtml(languages) : '') + '</div></div>' +
      '<button class="ghost" data-remove="' + escapeHtml(item.id) + '">卸载</button>' +
      '</div>';
  }).join('');
}

function availableRows(items) {
  return items.filter(function (item) { return !item.installed; }).map(function (item) {
    return '<div class="row">' +
      '<div class="meta"><div class="name">' + escapeHtml(item.name) + '</div>' +
      '<div class="sub">' + escapeHtml(item.file) + '</div></div>' +
      '<button class="primary" data-download="' + escapeHtml(item.id) + '">下载安装</button>' +
      '</div>';
  }).join('');
}

function storeRows(items) {
  return items.map(function (item) {
    const label = escapeHtml(item.displayName || item.name);
    const sub = escapeHtml(item.publisher) + ' · ' + escapeHtml(item.version) + ' · ' + (item.downloads || 0) + ' 次安装';
    return '<div class="row">' +
      '<div class="meta"><div class="name">' + label + '</div>' +
      '<div class="sub">' + sub + '</div></div>' +
      '<button class="primary" data-install="' + escapeHtml(item.publisher) + '|' + escapeHtml(item.name) + '|' + escapeHtml(item.version) + '">安装</button>' +
      '</div>';
  }).join('');
}

function storeInstalledRows(items) {
  return items.map(function (item) {
    return '<div class="row">' +
      '<div class="meta"><div class="name">' + escapeHtml(item.displayName || item.id) + '</div>' +
      '<div class="sub">' + escapeHtml(item.id) + ' · ' + escapeHtml(item.version) + '</div></div>' +
      '<button class="ghost" data-store-remove="' + escapeHtml(item.id) + '">移除</button>' +
      '</div>';
  }).join('');
}

function html(state) {
  const token = nonce();
  const installed = installedRows(state.installed);
  const available = availableRows(state.available);
  const storeInstalled = storeInstalledRows(state.storeInstalled);
  const results = storeRows(state.results);
  const sections = [];
  sections.push('<div class="section">语言工具链</div>');
  sections.push(installed || '<div class="empty">还没有安装语言扩展</div>');
  if (available) {
    sections.push('<div class="section">可下载的工具链</div>');
    sections.push(available);
  }
  sections.push('<div class="section">扩展商店 (Open VSX)</div>');
  sections.push('<div class="search"><input id="query" placeholder="搜索扩展，例如 python" /><button class="primary" id="search">搜索</button></div>');
  if (results) {
    sections.push('<div id="results">' + results + '</div>');
  } else if (state.searched) {
    sections.push('<div class="empty">没有找到匹配的扩展</div>');
  }
  if (storeInstalled) {
    sections.push('<div class="section">已安装的商店扩展</div>');
    sections.push('<div id="store-installed">' + storeInstalled + '</div>');
  }
  return '<!DOCTYPE html><html lang="zh"><head><meta charset="utf-8" />' +
    '<meta http-equiv="Content-Security-Policy" content="default-src \'none\'; style-src \'unsafe-inline\'; script-src \'nonce-' + token + '\';" />' +
    '<style>' +
    'body{margin:0;padding:8px;font-family:var(--vscode-font-family);color:var(--vscode-foreground);background:transparent;font-size:12px;}' +
    '.bar{display:flex;gap:6px;margin-bottom:10px;}' +
    '.bar button{flex:1;padding:6px 8px;border:1px solid var(--vscode-button-border,transparent);background:var(--vscode-button-background);color:var(--vscode-button-foreground);border-radius:4px;cursor:pointer;font-size:12px;}' +
    '.bar button.secondary{background:var(--vscode-button-secondaryBackground);color:var(--vscode-button-secondaryForeground);flex:0 0 auto;}' +
    '.section{margin:12px 0 6px;opacity:.6;font-size:11px;letter-spacing:.04em;text-transform:uppercase;}' +
    '.row{display:flex;align-items:center;gap:8px;padding:8px;border:1px solid var(--vscode-panel-border,#333);border-radius:6px;margin-bottom:6px;}' +
    '.meta{flex:1;min-width:0;}' +
    '.name{font-weight:600;overflow:hidden;text-overflow:ellipsis;white-space:nowrap;}' +
    '.sub{opacity:.7;margin-top:2px;overflow:hidden;text-overflow:ellipsis;white-space:nowrap;}' +
    '.ghost{background:transparent;color:var(--vscode-foreground);border:1px solid var(--vscode-panel-border,#444);border-radius:4px;padding:4px 8px;cursor:pointer;font-size:11px;}' +
    '.primary{background:var(--vscode-button-background);color:var(--vscode-button-foreground);border:none;border-radius:4px;padding:5px 10px;cursor:pointer;font-size:11px;}' +
    '.primary[disabled]{opacity:.5;cursor:default;}' +
    '.search{display:flex;gap:6px;margin-bottom:8px;}' +
    '.search input{flex:1;padding:5px 8px;border-radius:4px;border:1px solid var(--vscode-input-border,#444);background:var(--vscode-input-background,#1e1e1e);color:var(--vscode-input-foreground,#ddd);font-size:12px;}' +
    '.empty{opacity:.7;line-height:1.6;padding:4px 0 8px;}' +
    '</style></head><body>' +
    '<div class="bar"><button id="import">从本地 zip 导入</button><button class="secondary" id="refresh">刷新</button></div>' +
    sections.join('') +
    '<div class="empty" style="margin-top:10px">工具链来自 GitHub Releases 的 toolchains 标签，商店数据来自 Open VSX。安装商店扩展后需要重载窗口。</div>' +
    '<script nonce="' + token + '">' +
    'const api = acquireVsCodeApi();' +
    'document.getElementById("import").addEventListener("click",function(){api.postMessage({command:"import"});});' +
    'document.getElementById("refresh").addEventListener("click",function(){api.postMessage({command:"refresh"});});' +
    'document.querySelectorAll("[data-remove]").forEach(function(node){node.addEventListener("click",function(){api.postMessage({command:"remove",id:node.getAttribute("data-remove")});});});' +
    'document.querySelectorAll("[data-download]").forEach(function(node){node.addEventListener("click",function(){node.disabled=true;node.textContent="下载中...";api.postMessage({command:"download",id:node.getAttribute("data-download")});});});' +
    'document.querySelectorAll("[data-install]").forEach(function(node){node.addEventListener("click",function(){const parts=node.getAttribute("data-install").split("|");node.disabled=true;node.textContent="安装中...";api.postMessage({command:"store-install",publisher:parts[0],name:parts[1],version:parts[2]});});});' +
    'document.querySelectorAll("[data-store-remove]").forEach(function(node){node.addEventListener("click",function(){api.postMessage({command:"store-remove",id:node.getAttribute("data-store-remove")});});});' +
    'const button=document.getElementById("search");if(button){button.addEventListener("click",function(){const value=document.getElementById("query").value;api.postMessage({command:"store-search",query:value});});}' +
    'const input=document.getElementById("query");if(input){input.addEventListener("keydown",function(event){if(event.key==="Enter"){api.postMessage({command:"store-search",query:input.value});}});}' +
    '</script></body></html>';
}

class ExtensionViewProvider {
  constructor(context) {
    this.context = context;
    this.view = null;
    this.timer = null;
    this.state = { installed: [], available: [], storeInstalled: [], results: [], searched: false };
  }

  resolveWebviewView(view) {
    this.view = view;
    view.webview.options = { enableScripts: true };
    view.webview.onDidReceiveMessage(async (message) => {
      if (message.command === 'import') {
        try {
          await requestImport();
          this.pollUntilInstalled();
        } catch (error) {
          vscode.window.showErrorMessage('导入失败: ' + error);
        }
      } else if (message.command === 'download') {
        try {
          await vscode.window.withProgress({
            location: vscode.ProgressLocation.Notification,
            title: '正在下载语言扩展...',
            cancellable: false
          }, async function () {
            const result = await downloadExtension(message.id);
            if (!result || !result.ok) {
              throw new Error((result && result.error) || 'failed');
            }
          });
          await this.refresh();
          vscode.window.showInformationMessage('语言扩展安装完成，重新加载窗口后生效');
        } catch (error) {
          vscode.window.showErrorMessage('下载失败: ' + error);
          await this.refresh();
        }
      } else if (message.command === 'store-search') {
        try {
          this.state.results = await storeSearch(message.query || '');
          this.state.searched = true;
          this.render();
        } catch (error) {
          vscode.window.showErrorMessage('搜索失败: ' + error);
        }
      } else if (message.command === 'store-install') {
        try {
          await vscode.window.withProgress({
            location: vscode.ProgressLocation.Notification,
            title: '正在安装扩展...',
            cancellable: false
          }, async function () {
            const result = await storeInstall(message.publisher, message.name, message.version);
            if (!result || !result.ok) {
              throw new Error((result && result.error) || 'failed');
            }
          });
          await this.refresh();
          vscode.window.showInformationMessage('扩展已安装，重新加载窗口后生效');
        } catch (error) {
          vscode.window.showErrorMessage('安装失败: ' + error);
          await this.refresh();
        }
      } else if (message.command === 'store-remove') {
        try {
          await storeRemove(message.id);
          await this.refresh();
        } catch (error) {
          vscode.window.showErrorMessage('移除失败: ' + error);
        }
      } else if (message.command === 'remove') {
        try {
          await removeExtension(message.id);
          await this.refresh();
        } catch (error) {
          vscode.window.showErrorMessage('卸载失败: ' + error);
        }
      } else if (message.command === 'refresh') {
        await this.refresh();
      }
    });
    this.refresh();
  }

  pollUntilInstalled() {
    if (this.timer) {
      clearInterval(this.timer);
    }
    let known = null;
    const started = Date.now();
    this.timer = setInterval(async () => {
      try {
        const items = await listInstalled();
        if (known === null) {
          known = items.map(function (item) { return item.id; }).join(',');
        } else {
          const current = items.map(function (item) { return item.id; }).join(',');
          if (current !== known) {
            clearInterval(this.timer);
            this.timer = null;
            await this.refresh();
            vscode.window.showInformationMessage('语言扩展安装完成，重新加载窗口后生效');
            return;
          }
        }
        if (Date.now() - started > 300000) {
          clearInterval(this.timer);
          this.timer = null;
        }
      } catch (error) {
        clearInterval(this.timer);
        this.timer = null;
      }
    }, 1000);
  }

  render() {
    if (!this.view) {
      return;
    }
    this.view.webview.html = html(this.state);
  }

  async refresh() {
    if (!this.view) {
      return;
    }
    try {
      this.state.installed = await listInstalled();
      try {
        this.state.available = await listAvailable();
      } catch (error) {
        this.state.available = [];
      }
      try {
        this.state.storeInstalled = await storeList();
      } catch (error) {
        this.state.storeInstalled = [];
      }
      this.render();
    } catch (error) {
      this.state = { installed: [], available: [], storeInstalled: [], results: [], searched: false };
      this.render();
    }
  }
}

async function applyTheme() {
  try {
    const windowConfig = vscode.workspace.getConfiguration('window');
    if (windowConfig.get('autoDetectColorScheme')) {
      await windowConfig.update('autoDetectColorScheme', false, vscode.ConfigurationTarget.Global);
    }
    const workbench = vscode.workspace.getConfiguration('workbench');
    const current = String(workbench.get('colorTheme') || '');
    console.log('[android-ext] theme current=' + current + ' active=' + vscode.window.activeColorTheme.kind);
    if (current.toLowerCase().indexOf('dark') < 0) {
      await workbench.update('colorTheme', 'Dark Modern', vscode.ConfigurationTarget.Global);
      console.log('[android-ext] theme set to Dark Modern');
    }
  } catch (error) {
    console.log('[android-ext] theme update failed ' + error);
  }
}

function verifySurfaces() {
  setTimeout(async function () {
    try {
      await vscode.commands.executeCommand('workbench.action.openSettings');
      console.log('[android-ext] surface settings');
    } catch (error) {
      console.log('[android-ext] settings failed ' + error);
    }
  }, 18000);
  setTimeout(async function () {
    try {
      await vscode.commands.executeCommand('workbench.action.terminal.toggleTerminal');
      console.log('[android-ext] surface terminal');
    } catch (error) {
      console.log('[android-ext] terminal failed ' + error);
    }
  }, 26000);
  setTimeout(async function () {
    try {
      await vscode.commands.executeCommand('workbench.action.findInFiles');
      console.log('[android-ext] surface search');
    } catch (error) {
      console.log('[android-ext] search failed ' + error);
    }
  }, 30000);
  setTimeout(async function () {
    try {
      await vscode.commands.executeCommand('workbench.action.showCommands');
      console.log('[android-ext] surface palette');
    } catch (error) {
      console.log('[android-ext] palette failed ' + error);
    }
  }, 35000);
  setTimeout(async function () {
    try {
      await vscode.commands.executeCommand('workbench.action.closeQuickOpen');
      await vscode.commands.executeCommand('workbench.view.scm');
      console.log('[android-ext] surface scm');
    } catch (error) {
      console.log('[android-ext] scm failed ' + error);
    }
  }, 40000);
}

function activate(context) {
  console.log('[android-ext] ready');
  applyTheme();
  verifySurfaces();

  const provider = new ExtensionViewProvider(context);
  context.subscriptions.push(
    vscode.window.registerWebviewViewProvider('androidExt.list', provider, { webviewOptions: { retainContextWhenHidden: true } })
  );
  context.subscriptions.push(vscode.commands.registerCommand('androidExt.open', async function () {
    await vscode.commands.executeCommand('androidExt.list.focus');
  }));
  context.subscriptions.push(vscode.commands.registerCommand('androidExt.import', async function () {
    try {
      await requestImport();
      provider.pollUntilInstalled();
    } catch (error) {
      vscode.window.showErrorMessage('导入失败: ' + error);
    }
  }));
  context.subscriptions.push(vscode.commands.registerCommand('androidExt.manage', async function () {
    await vscode.commands.executeCommand('androidExt.list.focus');
    await provider.refresh();
  }));
}

function deactivate() {}

module.exports = { activate: activate, deactivate: deactivate };