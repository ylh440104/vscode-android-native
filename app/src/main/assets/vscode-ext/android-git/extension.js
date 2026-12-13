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

function activate(context) {
  const root = vscode.Uri.parse('android:/');
  const scm = vscode.scm.createSourceControl('android-git', 'Git', root);
  scm.inputBox.placeholder = 'Message (native commit is read only)';
  const changes = scm.createResourceGroup('workingTree', 'Changes');
  const branchItem = vscode.window.createStatusBarItem(vscode.StatusBarAlignment.Left, 100);
  branchItem.text = '$(git-branch) git';
  branchItem.command = 'workbench.view.scm';
  branchItem.show();

  async function refresh() {
    try {
      const status = await call('/native/git/status');
      if (!status.isRepository) {
        branchItem.text = '$(git-branch) no repository';
        changes.label = 'Changes';
        changes.resourceStates = [];
        return;
      }
      branchItem.text = '$(git-branch) ' + status.branch + '  ' + status.changes.length;
      changes.label = 'Changes (' + status.changes.length + ')';
      changes.resourceStates = (status.changes || []).map(function (change) {
        const decorations = { tooltip: change.kind };
        if (change.kind === 'D') {
          decorations.strikeThrough = true;
        }
        return { resourceUri: vscode.Uri.parse('android:/' + change.path), decorations: decorations };
      });
    } catch (error) {
      console.log('[android-git] refresh failed ' + error);
    }
  }

  context.subscriptions.push(vscode.commands.registerCommand('androidGit.refresh', refresh));
  context.subscriptions.push(vscode.commands.registerCommand('androidGit.commit', async function () {
    const message = scm.inputBox.value || 'Update from VS Code for Android';
    const result = await call('/native/git/commit?message=' + encodeURIComponent(message) + '&author=' + encodeURIComponent('android') + '&email=' + encodeURIComponent('android@localhost'));
    if (result && result.ok) {
      scm.inputBox.value = '';
      await refresh();
    }
  }));
  scm.acceptInputCommand = { command: 'androidGit.commit', title: 'Commit' };
  context.subscriptions.push(vscode.commands.registerCommand('androidGit.push', async function () {
    const configuration = vscode.workspace.getConfiguration('androidGit');
    const owner = configuration.get('owner', '');
    const repo = configuration.get('repo', '');
    const token = configuration.get('token', '');
    const branch = configuration.get('branch', 'main') || 'main';
    if (!owner || !repo || !token) {
      vscode.window.showErrorMessage('Set androidGit.owner, androidGit.repo and androidGit.token in Settings first.');
      return;
    }
    const message = scm.inputBox.value || 'Update from VS Code for Android';
    const result = await call('/native/git/push?owner=' + encodeURIComponent(owner) +
      '&repo=' + encodeURIComponent(repo) +
      '&branch=' + encodeURIComponent(branch) +
      '&token=' + encodeURIComponent(token) +
      '&message=' + encodeURIComponent(message));
    if (result && result.ok) {
      vscode.window.showInformationMessage('Pushed to ' + owner + '/' + repo + ':' + branch + ' (' + result.commit.substring(0, 7) + ')');
    } else {
      vscode.window.showErrorMessage('Push failed: ' + (result && result.error ? result.error : 'unknown'));
    }
  }));
  context.subscriptions.push(vscode.commands.registerCommand('androidGit.init', async function () {
    await call('/native/git/init');
    await refresh();
  }));
  setTimeout(refresh, 3000);
  setInterval(refresh, 15000);
}

function deactivate() {}

module.exports = { activate: activate, deactivate: deactivate };
