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

class TaskTerminal {
  constructor(command, name) {
    this.command = command;
    this.name = name;
    this.writeEmitter = new vscode.EventEmitter();
    this.closeEmitter = new vscode.EventEmitter();
    this.onDidWrite = this.writeEmitter.event;
    this.onDidClose = this.closeEmitter.event;
    this.session = null;
    this.offset = 0;
    this.timer = null;
  }

  async open() {
    this.writeEmitter.fire('\u001b[1m' + this.name + '\u001b[0m\r\n');
    const base = await nativeBase();
    const started = await (await fetch(base + '/native/term/start')).json();
    this.session = started.session;
    const write = await fetch(base + '/native/term/write?session=' + this.session + '&data=' + encodeURIComponent(this.command + '\n'));
    await write.text();
    this.timer = setInterval(async () => {
      try {
        const response = await fetch(base + '/native/term/read?session=' + this.session + '&offset=' + this.offset);
        const chunk = await response.json();
        this.offset = chunk.offset || this.offset;
        if (chunk.data) {
          this.writeEmitter.fire(String(chunk.data).replace(/\r?\n/g, '\r\n'));
        }
      } catch (error) {
        this.writeEmitter.fire('任务输出读取失败: ' + error + '\r\n');
      }
    }, 150);
  }

  close() {
    if (this.timer) {
      clearInterval(this.timer);
      this.timer = null;
    }
    if (this.session) {
      const base = nativeBase();
      base.then(function (url) {
        fetch(url + '/native/term/stop?session=' + this.session).catch(function () {});
      });
      this.session = null;
    }
    this.closeEmitter.fire(0);
  }

  handleInput(data) {
    if (data === '\r') {
      this.closeEmitter.fire(0);
    }
  }
}

function buildTask(definition, scope, name) {
  const command = definition.command || 'echo android task';
  const execution = new vscode.CustomExecution(async function () {
    return new TaskTerminal(command, name || 'Android Task');
  });
  return new vscode.Task(definition, scope, name || 'Android Task', 'android', execution, []);
}

function activate(context) {
  context.subscriptions.push(vscode.commands.registerCommand('androidTask.run', async function () {
    const command = await vscode.window.showInputBox({ prompt: '要执行的命令', value: 'go build ./...' });
    if (!command) {
      return;
    }
    const task = buildTask({ type: 'android', command: command }, vscode.TaskScope.Workspace, command);
    await vscode.tasks.executeTask(task);
  }));

  console.log('[android-task] provider registered');
  context.subscriptions.push(vscode.tasks.registerTaskProvider('android', {
    provideTasks: function () {
      return [buildTask({ type: 'android', command: 'pwd' }, vscode.TaskScope.Workspace, '当前目录')];
    },
    resolveTask: function (task) {
      return buildTask(task.definition, task.scope, task.name);
    }
  }));
}

function deactivate() {}

module.exports = { activate: activate, deactivate: deactivate };