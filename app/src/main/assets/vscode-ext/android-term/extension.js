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

function createSession() {
  const writeEmitter = new vscode.EventEmitter();
  const closeEmitter = new vscode.EventEmitter();
  let session = null;
  let offset = 0;
  let timer = null;
  let buffer = '';
  let pendingPrompt = false;
  let lastData = 0;

  function prompt() {
    writeEmitter.fire('\u001b[32m$\u001b[0m ');
  }

  async function poll() {
    if (!session) {
      return;
    }
    try {
      const chunk = await call('/native/term/read?session=' + session + '&offset=' + offset);
      if (chunk && chunk.ok) {
        offset = chunk.offset || offset;
        if (chunk.data && chunk.data.length > 0) {
          lastData = Date.now();
          writeEmitter.fire(String(chunk.data).replace(/\r?\n/g, '\r\n'));
        }
      }
      if (pendingPrompt && Date.now() - lastData > 250) {
        pendingPrompt = false;
        prompt();
      }
    } catch (error) {
      writeEmitter.fire('终端读取失败: ' + error + '\r\n');
    }
  }

  const pty = {
    onDidWrite: writeEmitter.event,
    onDidClose: closeEmitter.event,
    open: async function () {
      writeEmitter.fire('Android 原生 Shell（工作区根目录）\r\n');
      const started = await call('/native/term/start');
      session = started.session;
      timer = setInterval(poll, 120);
      pendingPrompt = true;
      lastData = Date.now();
    },
    close: function () {
      if (timer) {
        clearInterval(timer);
        timer = null;
      }
      if (session) {
        call('/native/term/stop?session=' + session).catch(function () {});
        session = null;
      }
    },
    handleInput: function (data) {
      if (!session) {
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
        call('/native/term/write?session=' + session + '&data=' + encodeURIComponent(command + '\n')).catch(function () {});
        pendingPrompt = true;
        lastData = Date.now();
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
      if (data === '\u0004') {
        closeEmitter.fire();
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
    createSession();
  }));
  setTimeout(function () {
    createSession();
  }, 4000);
}

function deactivate() {}

module.exports = { activate: activate, deactivate: deactivate };
