const vscode = require('vscode');

let nativeConfig = null;

async function nativeBase() {
  if (nativeConfig) {
    return 'http://127.0.0.1:' + nativeConfig.port;
  }
  const response = await fetch(self.location.origin + '/native/config', { cache: 'no-store' });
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

function html(installed, available) {
  const token = nonce();
  const installedBody = installedRows(installed);
  const availableBody = availableRows(available);
  const installedSection = '<div class="section">已安装</div>' + (installedBody || '<div class="empty">还没有安装语言扩展</div>');
  const availableSection = availableBody
    ? '<div class="section">可安装</div>' + availableBody
    : '';
  return '<!DOCTYPE html><html lang="zh"><head><meta charset="utf-8" />' +
    '<meta http-equiv="Content-Security-Policy" content="default-src \'none\'; style-src \'unsafe-inline\'; script-src \'nonce-' + token + '\';" />' +
    '<style>' +
    'body{margin:0;padding:8px;font-family:var(--vscode-font-family);color:var(--vscode-foreground);background:transparent;font-size:12px;}' +
    '.bar{display:flex;gap:6px;margin-bottom:10px;}' +
    '.bar button{flex:1;padding:6px 8px;border:1px solid var(--vscode-button-border,transparent);background:var(--vscode-button-background);color:var(--vscode-button-foreground);border-radius:4px;cursor:pointer;font-size:12px;}' +
    '.bar button.secondary{background:var(--vscode-button-secondaryBackground);color:var(--vscode-button-secondaryForeground);flex:0 0 auto;}' +
    '.section{margin:10px 0 6px;opacity:.6;font-size:11px;letter-spacing:.04em;text-transform:uppercase;}' +
    '.row{display:flex;align-items:center;gap:8px;padding:8px;border:1px solid var(--vscode-panel-border,#333);border-radius:6px;margin-bottom:6px;}' +
    '.meta{flex:1;min-width:0;}' +
    '.name{font-weight:600;overflow:hidden;text-overflow:ellipsis;white-space:nowrap;}' +
    '.sub{opacity:.7;margin-top:2px;overflow:hidden;text-overflow:ellipsis;white-space:nowrap;}' +
    '.ghost{background:transparent;color:var(--vscode-foreground);border:1px solid var(--vscode-panel-border,#444);border-radius:4px;padding:4px 8px;cursor:pointer;font-size:11px;}' +
    '.primary{background:var(--vscode-button-background);color:var(--vscode-button-foreground);border:none;border-radius:4px;padding:5px 10px;cursor:pointer;font-size:11px;}' +
    '.primary[disabled]{opacity:.5;cursor:default;}' +
    '.empty{opacity:.7;line-height:1.6;padding:4px 0 8px;}' +
    '</style></head><body>' +
    '<div class="bar"><button id="import">从本地 zip 导入</button><button class="secondary" id="refresh">刷新</button></div>' +
    installedSection + availableSection +
    '<div class="empty" style="margin-top:10px">扩展包来自 GitHub Releases 的 toolchains 标签。下载安装一次后即可离线使用。</div>' +
    '<script nonce="' + token + '">' +
    'const api = acquireVsCodeApi();' +
    'document.getElementById("import").addEventListener("click",function(){api.postMessage({command:"import"});});' +
    'document.getElementById("refresh").addEventListener("click",function(){api.postMessage({command:"refresh"});});' +
    'document.querySelectorAll("[data-remove]").forEach(function(node){node.addEventListener("click",function(){api.postMessage({command:"remove",id:node.getAttribute("data-remove")});});});' +
    'document.querySelectorAll("[data-download]").forEach(function(node){node.addEventListener("click",function(){node.disabled=true;node.textContent="下载中...";api.postMessage({command:"download",id:node.getAttribute("data-download")});});});' +
    '</script></body></html>';
}

class ExtensionViewProvider {
  constructor(context) {
    this.context = context;
    this.view = null;
    this.timer = null;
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
        if (Date.now() - started > 120000) {
          clearInterval(this.timer);
          this.timer = null;
        }
      } catch (error) {
        clearInterval(this.timer);
        this.timer = null;
      }
    }, 1000);
  }

  async refresh() {
    if (!this.view) {
      return;
    }
    try {
      const installed = await listInstalled();
      let available = [];
      try {
        available = await listAvailable();
      } catch (error) {
        available = [];
      }
      this.view.webview.html = html(installed, available);
    } catch (error) {
      this.view.webview.html = html([], []);
    }
  }
}

function activate(context) {
  console.log('[android-ext] ready');
  setTimeout(async function () {
    try {
      await vscode.commands.executeCommand('workbench.view.extensions');
      console.log('[android-ext] extensions view opened');
      await vscode.commands.executeCommand('workbench.extensions.search', 'python');
      console.log('[android-ext] extensions search issued');
    } catch (error) {
      console.log('[android-ext] extensions search failed ' + error);
    }
  }, 12000);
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
