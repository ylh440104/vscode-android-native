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

async function listExtensions() {
  const base = await nativeBase();
  const response = await fetch(base + '/native/ext/list', { cache: 'no-store' });
  const data = await response.json();
  return data.items || [];
}

async function importExtension() {
  const base = await nativeBase();
  await fetch(base + '/native/ext/import', { method: 'POST' });
  vscode.window.showInformationMessage('选择 zip 语言扩展包，导入完成后可在“管理语言扩展”中查看');
  let known = new Set();
  try {
    known = new Set((await listExtensions()).map(function (item) { return item.id; }));
  } catch (error) {
    known = new Set();
  }
  const timer = setInterval(async function () {
    try {
      const items = await listExtensions();
      for (const item of items) {
        if (!known.has(item.id)) {
          clearInterval(timer);
          vscode.window.showInformationMessage('已安装语言扩展: ' + item.name + ' ' + item.version);
          return;
        }
      }
    } catch (error) {
      clearInterval(timer);
    }
  }, 1000);
  setTimeout(function () {
    clearInterval(timer);
  }, 120000);
}

async function manageExtensions() {
  const items = await listExtensions();
  if (!items.length) {
    vscode.window.showInformationMessage('没有已安装的语言扩展');
    return;
  }
  const picked = await vscode.window.showQuickPick(
    items.map(function (item) {
      return {
        label: item.name + ' ' + item.version,
        description: (item.languages || []).join(', '),
        id: item.id
      };
    }),
    { placeHolder: '选择要移除的语言扩展' }
  );
  if (!picked) {
    return;
  }
  const base = await nativeBase();
  await fetch(base + '/native/ext/remove?id=' + encodeURIComponent(picked.id), { method: 'POST' });
  vscode.window.showInformationMessage('已移除语言扩展: ' + picked.label);
}

function activate(context) {
  context.subscriptions.push(vscode.commands.registerCommand('androidExt.import', async function () {
    try {
      await importExtension();
    } catch (error) {
      vscode.window.showErrorMessage('导入失败: ' + error);
    }
  }));
  context.subscriptions.push(vscode.commands.registerCommand('androidExt.manage', async function () {
    try {
      await manageExtensions();
    } catch (error) {
      vscode.window.showErrorMessage('管理失败: ' + error);
    }
  }));
}

function deactivate() {}

module.exports = { activate: activate, deactivate: deactivate };
