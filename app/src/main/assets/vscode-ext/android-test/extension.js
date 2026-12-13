const vscode = require('vscode');

function activate(context) {
  console.log('[android-test] activated version=' + vscode.version);
}

function deactivate() {}

module.exports = { activate: activate, deactivate: deactivate };
