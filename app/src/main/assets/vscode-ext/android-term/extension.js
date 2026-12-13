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

async function execute(command) {
  const base = await nativeBase();
  const response = await fetch(base + '/native/term/exec?cmd=' + encodeURIComponent(command), { cache: 'no-store' });
  return await response.text();
}

function createTerminal() {
  const writeEmitter = new vscode.EventEmitter();
  const closeEmitter = new vscode.EventEmitter();
  let buffer = '';
  let busy = false;
  const prompt = function () {
    writeEmitter.fire('\u001b[32m$\u001b[0m ');
  };
  const pty = {
    onDidWrite: writeEmitter.event,
    onDidClose: closeEmitter.event,
    open: function () {
      writeEmitter.fire('Android native shell (sh) - workspace root\r\n');
      prompt();
    },
    close: function () {},
    handleInput: function (data) {
      if (busy) {
        return;
      }
      if (data === '\r') {
        writeEmitter.fire('\r\n');
        const command = buffer;
        buffer = '';
        if (command.trim().length === 0) {
          prompt();
          return;
        }
        busy = true;
        execute(command).then(function (output) {
          if (output && output.length > 0) {
            writeEmitter.fire(output.replace(/\n/g, '\r\n'));
          }
          busy = false;
          prompt();
        }).catch(function (error) {
          writeEmitter.fire('terminal error: ' + error + '\r\n');
          busy = false;
          prompt();
        });
        return;
      }
      if (data === '\u007f') {
        if (buffer.length > 0) {
          buffer = buffer.slice(0, -1);
          writeEmitter.fire('\b \b');
        }
        return;
      }
      if (data === '\u0003') {
        buffer = '';
        writeEmitter.fire('^C\r\n');
        prompt();
        return;
      }
      buffer += data;
      writeEmitter.fire(data);
    }
  };
  const terminal = vscode.window.createTerminal({ name: 'Android Shell', pty: pty });
  terminal.show();
}

function activate(context) {
  context.subscriptions.push(vscode.commands.registerCommand('androidTerm.create', function () {
    createTerminal();
  }));
  setTimeout(function () {
    createTerminal();
  }, 4000);
}

function deactivate() {}

module.exports = { activate: activate, deactivate: deactivate };
