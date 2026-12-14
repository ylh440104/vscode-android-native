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
  return text ? JSON.parse(text) : {};
}

async function callText(path) {
  const base = await nativeBase();
  const response = await fetch(base + path, { cache: 'no-store' });
  return response.text();
}

class HistoryProvider {
  constructor() {
    this.emitter = new vscode.EventEmitter();
    this.onDidChangeTreeData = this.emitter.event;
    this.commits = [];
    this.branch = '';
  }

  refresh() {
    this.emitter.fire();
  }

  getTreeItem(item) {
    return item;
  }

  async getChildren(element) {
    if (element) {
      if (!element.hash) {
        return [];
      }
      const result = await call('/native/git/commit/files?hash=' + encodeURIComponent(element.hash));
      const files = result.files || [];
      return files.map(function (file) {
        const item = new vscode.TreeItem(file.path, vscode.TreeItemCollapsibleState.None);
        item.description = file.changeType;
        item.iconPath = new vscode.ThemeIcon('file');
        item.contextValue = 'androidGitCommitFile';
        item.command = {
          command: 'androidGit.showCommitFile',
          title: 'Show file diff',
          arguments: [element.hash, file.path]
        };
        return item;
      });
    }
    const result = await call('/native/git/log?limit=100');
    this.commits = result.commits || [];
    const status = await call('/native/git/status');
    this.branch = status.branch || '';
    return this.commits.map(function (commit) {
      const refs = (commit.refs || []).join(', ');
      const item = new vscode.TreeItem(commit.subject || commit.shortHash, vscode.TreeItemCollapsibleState.Collapsed);
      item.description = commit.shortHash + (refs ? '  ' + refs : '');
      item.tooltip = commit.message + '\n' + commit.author + '  ' + new Date(commit.time).toLocaleString();
      item.iconPath = new vscode.ThemeIcon('git-commit');
      item.contextValue = 'androidGitCommit';
      item.hash = commit.hash;
      return item;
    });
  }
}

class DiffProvider {
  constructor() {
    this.emitter = new vscode.EventEmitter();
    this.onDidChangeEmitter = this.emitter;
    this.onDidChange = this.emitter.event;
    this.cache = new Map();
  }

  async provideTextDocumentContent(uri) {
    const params = new URLSearchParams(uri.query);
    const path = params.get('path') || '';
    const commit = params.get('commit') || '';
    const staged = params.get('staged') || 'false';
    const key = commit + '|' + path + '|' + staged;
    if (!this.cache.has(key)) {
      const body = await callText('/native/git/diff?path=' + encodeURIComponent(path) +
        '&staged=' + encodeURIComponent(staged) +
        '&commit=' + encodeURIComponent(commit));
      this.cache.set(key, body || '');
    }
    return this.cache.get(key);
  }
}

async function openDiff(path, commit, staged) {
  const query = 'path=' + encodeURIComponent(path || '') +
    '&commit=' + encodeURIComponent(commit || '') +
    '&staged=' + encodeURIComponent(staged ? 'true' : 'false');
  const label = commit ? commit.slice(0, 8) : (path || 'workspace') + (staged ? ' (staged)' : '');
  const uri = vscode.Uri.parse('android-git-diff:diff?' + query);
  const document = await vscode.workspace.openTextDocument(uri);
  await vscode.window.showTextDocument(document, { preview: true });
}

function activate(context) {
  const root = vscode.Uri.parse('android:/');
  const scm = vscode.scm.createSourceControl('android-git', 'Git', root);
  scm.inputBox.placeholder = '提交信息';
  const staged = scm.createResourceGroup('index', '暂存的更改');
  const changes = scm.createResourceGroup('workingTree', '更改');
  const history = new HistoryProvider();
  const diffProvider = new DiffProvider();
  const tree = vscode.window.createTreeView('androidGit.history', {
    treeDataProvider: history,
    showCollapseAll: false
  });
  const branchItem = vscode.window.createStatusBarItem(vscode.StatusBarAlignment.Left, 100);
  branchItem.text = '$(git-branch) git';
  branchItem.command = 'androidGit.checkout';
  branchItem.show();

  async function refresh() {
    try {
      const status = await call('/native/git/status');
      if (!status.isRepository) {
        branchItem.text = '$(git-branch) 无仓库';
        staged.label = '暂存的更改';
        changes.label = '更改';
        staged.resourceStates = [];
        changes.resourceStates = [];
        history.refresh();
        return;
      }
      branchItem.text = '$(git-branch) ' + status.branch + '  ' + (status.changes || []).length;
      const all = status.changes || [];
      const stagedChanges = all.filter(function (change) { return change.staged; });
      const workingChanges = all.filter(function (change) { return !change.staged; });
      staged.label = '暂存的更改 (' + stagedChanges.length + ')';
      changes.label = '更改 (' + workingChanges.length + ')';
      staged.resourceStates = stagedChanges.map(function (change) {
        return { resourceUri: vscode.Uri.parse('android:/' + change.path), decorations: { tooltip: change.kind } };
      });
      changes.resourceStates = workingChanges.map(function (change) {
        const decorations = { tooltip: change.kind };
        if (change.kind === 'D') {
          decorations.strikeThrough = true;
        }
        if (change.kind === 'U') {
          decorations.tooltip = '未跟踪';
        }
        return { resourceUri: vscode.Uri.parse('android:/' + change.path), decorations: decorations };
      });
      history.refresh();
    } catch (error) {
      console.log('[android-git] refresh failed ' + error);
    }
  }

  function relativePath(uri) {
    if (!uri) {
      return '';
    }
    return uri.path.replace(/^\//, '');
  }

  context.subscriptions.push(tree);
  context.subscriptions.push(vscode.workspace.registerTextDocumentContentProvider('android-git-diff', diffProvider));
  context.subscriptions.push(vscode.commands.registerCommand('androidGit.refresh', refresh));

  context.subscriptions.push(vscode.commands.registerCommand('androidGit.stage', async function (uri) {
    await call('/native/git/stage?path=' + encodeURIComponent(relativePath(uri)));
    await refresh();
  }));

  context.subscriptions.push(vscode.commands.registerCommand('androidGit.stageAll', async function () {
    await call('/native/git/stage?path=');
    await refresh();
  }));

  context.subscriptions.push(vscode.commands.registerCommand('androidGit.unstage', async function (uri) {
    await call('/native/git/unstage?path=' + encodeURIComponent(relativePath(uri)));
    await refresh();
  }));

  context.subscriptions.push(vscode.commands.registerCommand('androidGit.unstageAll', async function () {
    await call('/native/git/unstage?path=');
    await refresh();
  }));

  context.subscriptions.push(vscode.commands.registerCommand('androidGit.discard', async function (uri) {
    const answer = await vscode.window.showWarningMessage('确定丢弃 ' + relativePath(uri) + ' 的更改？', { modal: true }, '丢弃');
    if (answer !== '丢弃') {
      return;
    }
    await call('/native/git/discard?path=' + encodeURIComponent(relativePath(uri)));
    await refresh();
  }));

  context.subscriptions.push(vscode.commands.registerCommand('androidGit.diff', async function (uri) {
    await openDiff(relativePath(uri), '', false);
  }));

  context.subscriptions.push(vscode.commands.registerCommand('androidGit.showCommit', async function (hash) {
    await openDiff('', hash, false);
  }));

  context.subscriptions.push(vscode.commands.registerCommand('androidGit.commit', async function () {
    const message = scm.inputBox.value || 'Update from VS Code for Android';
    await call('/native/git/stage?path=');
    const result = await call('/native/git/commit?message=' + encodeURIComponent(message) +
      '&author=' + encodeURIComponent('android') +
      '&email=' + encodeURIComponent('android@localhost'));
    if (result && result.ok) {
      scm.inputBox.value = '';
      await refresh();
    } else {
      vscode.window.showErrorMessage('提交失败: ' + (result.error || 'unknown'));
    }
  }));

  context.subscriptions.push(vscode.commands.registerCommand('androidGit.checkout', async function () {
    const info = await call('/native/git/branches');
    const branches = info.branches || [];
    const items = branches.map(function (branch) {
      return { label: branch.name, description: branch.hash.slice(0, 8) + (branch.name === info.current ? '  (当前)' : '') };
    });
    const picked = await vscode.window.showQuickPick(items, { placeHolder: '切换分支' });
    if (!picked) {
      return;
    }
    const result = await call('/native/git/checkout?name=' + encodeURIComponent(picked.label));
    if (result && result.ok) {
      await refresh();
    } else {
      vscode.window.showErrorMessage('切换失败: ' + (result.error || 'unknown'));
    }
  }));

  context.subscriptions.push(vscode.commands.registerCommand('androidGit.push', async function () {
    const configuration = vscode.workspace.getConfiguration('androidGit');
    const owner = configuration.get('owner', '');
    const repo = configuration.get('repo', '');
    const token = configuration.get('token', '');
    const branch = configuration.get('branch', 'main') || 'main';
    if (!owner || !repo || !token) {
      vscode.window.showErrorMessage('请先在设置中填写 androidGit.owner、androidGit.repo、androidGit.token');
      return;
    }
    const message = scm.inputBox.value || 'Update from VS Code for Android';
    const result = await call('/native/git/push?owner=' + encodeURIComponent(owner) +
      '&repo=' + encodeURIComponent(repo) +
      '&branch=' + encodeURIComponent(branch) +
      '&token=' + encodeURIComponent(token) +
      '&message=' + encodeURIComponent(message));
    if (result && result.ok) {
      vscode.window.showInformationMessage('已推送');
    } else {
      vscode.window.showErrorMessage('推送失败: ' + (result.error || 'unknown'));
    }
  }));

  context.subscriptions.push(vscode.commands.registerCommand('androidGit.showCommitFile', async function (hash, path) {
    await openDiff(path, hash, false);
  }));

  context.subscriptions.push(vscode.commands.registerCommand('androidGit.remoteSetup', async function () {
    const configuration = vscode.workspace.getConfiguration('androidGit');
    const owner = await vscode.window.showInputBox({ prompt: 'GitHub 用户名', value: configuration.get('owner', '') });
    if (!owner) {
      return;
    }
    const repo = await vscode.window.showInputBox({ prompt: 'GitHub 仓库名', value: configuration.get('repo', '') });
    if (!repo) {
      return;
    }
    const result = await call('/native/git/remote?owner=' + encodeURIComponent(owner) + '&repo=' + encodeURIComponent(repo));
    if (result && result.ok) {
      await configuration.update('owner', owner, vscode.ConfigurationTarget.Global);
      await configuration.update('repo', repo, vscode.ConfigurationTarget.Global);
      vscode.window.showInformationMessage('远程仓库已设置为 ' + result.url);
    } else {
      vscode.window.showErrorMessage('设置远程失败: ' + (result.error || 'unknown'));
    }
  }));

  context.subscriptions.push(vscode.commands.registerCommand('androidGit.fetch', async function () {
    const token = vscode.workspace.getConfiguration('androidGit').get('token', '');
    if (!token) {
      vscode.window.showErrorMessage('请先设置 androidGit.token');
      return;
    }
    const result = await call('/native/git/fetch?token=' + encodeURIComponent(token));
    if (result && result.ok) {
      vscode.window.showInformationMessage('已获取远程更新');
    } else {
      vscode.window.showErrorMessage('获取失败: ' + (result.error || 'unknown'));
    }
    await refresh();
  }));

  context.subscriptions.push(vscode.commands.registerCommand('androidGit.pull', async function () {
    const configuration = vscode.workspace.getConfiguration('androidGit');
    const token = configuration.get('token', '');
    const branch = configuration.get('branch', 'main') || 'main';
    if (!token) {
      vscode.window.showErrorMessage('请先设置 androidGit.token');
      return;
    }
    const result = await call('/native/git/pull?token=' + encodeURIComponent(token) + '&branch=' + encodeURIComponent(branch));
    if (result && result.ok) {
      vscode.window.showInformationMessage('已拉取');
    } else {
      vscode.window.showErrorMessage('拉取失败: ' + (result.error || result.status || 'unknown'));
    }
    await refresh();
  }));

  context.subscriptions.push(vscode.commands.registerCommand('androidGit.pushRemote', async function () {
    const configuration = vscode.workspace.getConfiguration('androidGit');
    const token = configuration.get('token', '');
    const branch = configuration.get('branch', 'main') || 'main';
    if (!token) {
      vscode.window.showErrorMessage('请先设置 androidGit.token');
      return;
    }
    const result = await call('/native/git/push-remote?token=' + encodeURIComponent(token) + '&branch=' + encodeURIComponent(branch));
    if (result && result.ok) {
      vscode.window.showInformationMessage('已推送');
    } else {
      vscode.window.showErrorMessage('推送失败: ' + (result.error || 'unknown'));
    }
  }));

  context.subscriptions.push(vscode.commands.registerCommand('androidGit.openCommit', async function (hash) {
    const result = await call('/native/git/commit/files?hash=' + encodeURIComponent(hash));
    const files = result.files || [];
    if (files.length === 0) {
      vscode.window.showInformationMessage('该提交没有文件变更');
      return;
    }
    const items = files.map(function (file) {
      return { label: file.path, description: file.changeType };
    });
    const picked = await vscode.window.showQuickPick(items, { placeHolder: '提交 ' + hash.slice(0, 8) + ' 的文件' });
    if (picked) {
      await openDiff(picked.label, hash, false);
    }
  }));

  context.subscriptions.push(vscode.commands.registerCommand('androidGit.createBranch', async function () {
    const name = await vscode.window.showInputBox({ prompt: '新分支名称' });
    if (!name) {
      return;
    }
    const result = await call('/native/git/branch/create?name=' + encodeURIComponent(name) + '&checkout=true');
    if (result && result.ok) {
      await refresh();
    } else {
      vscode.window.showErrorMessage('创建分支失败: ' + (result.error || 'unknown'));
    }
  }));

  context.subscriptions.push(vscode.commands.registerCommand('androidGit.deleteBranch', async function () {
    const info = await call('/native/git/branches');
    const branches = (info.branches || []).filter(function (branch) { return branch.name !== info.current; });
    if (branches.length === 0) {
      vscode.window.showInformationMessage('没有可删除的分支');
      return;
    }
    const picked = await vscode.window.showQuickPick(branches.map(function (branch) { return branch.name; }), { placeHolder: '删除分支' });
    if (!picked) {
      return;
    }
    const result = await call('/native/git/branch/delete?name=' + encodeURIComponent(picked));
    if (result && result.ok) {
      await refresh();
    } else {
      vscode.window.showErrorMessage('删除分支失败: ' + (result.error || 'unknown'));
    }
  }));

  context.subscriptions.push(vscode.commands.registerCommand('androidGit.merge', async function () {
    const info = await call('/native/git/branches');
    const branches = (info.branches || []).filter(function (branch) { return branch.name !== info.current; });
    const picked = await vscode.window.showQuickPick(branches.map(function (branch) { return branch.name; }), { placeHolder: '合并分支到当前分支' });
    if (!picked) {
      return;
    }
    const result = await call('/native/git/merge?name=' + encodeURIComponent(picked));
    if (result && result.conflicts) {
      vscode.window.showWarningMessage('合并存在冲突，请解决后提交');
    } else if (result && result.ok) {
      vscode.window.showInformationMessage('已合并 ' + picked);
    } else {
      vscode.window.showErrorMessage('合并失败: ' + (result.error || result.status || 'unknown'));
    }
    await refresh();
  }));

  context.subscriptions.push(vscode.commands.registerCommand('androidGit.stashSave', async function () {
    const message = await vscode.window.showInputBox({ prompt: '暂存说明', value: 'WIP' });
    const result = await call('/native/git/stash?action=create&message=' + encodeURIComponent(message || 'WIP'));
    if (result && result.ok) {
      await refresh();
    } else {
      vscode.window.showErrorMessage('暂存失败: ' + (result.error || 'unknown'));
    }
  }));

  context.subscriptions.push(vscode.commands.registerCommand('androidGit.stashApply', async function () {
    const result = await call('/native/git/stash?action=apply&index=0');
    if (result && result.ok) {
      await refresh();
    } else {
      vscode.window.showErrorMessage('应用暂存失败: ' + (result.error || 'unknown'));
    }
  }));

  context.subscriptions.push(vscode.commands.registerCommand('androidGit.stashPop', async function () {
    const result = await call('/native/git/stash?action=pop&index=0');
    if (result && result.ok) {
      await refresh();
    } else {
      vscode.window.showErrorMessage('弹出暂存失败: ' + (result.error || 'unknown'));
    }
  }));

  context.subscriptions.push(vscode.commands.registerCommand('androidGit.createTag', async function () {
    const name = await vscode.window.showInputBox({ prompt: '标签名称' });
    if (!name) {
      return;
    }
    const result = await call('/native/git/tag/create?name=' + encodeURIComponent(name));
    if (result && result.ok) {
      vscode.window.showInformationMessage('已创建标签 ' + name);
    } else {
      vscode.window.showErrorMessage('创建标签失败: ' + (result.error || 'unknown'));
    }
  }));

  scm.acceptInputCommand = { command: 'androidGit.commit', title: '提交' };
  branchItem.command = 'androidGit.checkout';
  refresh();
  const timer = setInterval(refresh, 15000);
  context.subscriptions.push({ dispose: function () { clearInterval(timer); } });
}

function deactivate() {}

module.exports = { activate: activate, deactivate: deactivate };