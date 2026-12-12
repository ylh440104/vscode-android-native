(function () {
  if (!window.ElectronNative) {
    window.electron = { missing: true };
    return;
  }
  var listeners = {};
  function parse(text) {
    try {
      return JSON.parse(text);
    } catch (error) {
      return { error: String(text) };
    }
  }
  function invoke(channel) {
    var args = Array.prototype.slice.call(arguments, 1);
    return parse(window.ElectronNative.invoke(channel, JSON.stringify(args)));
  }
  function send(channel) {
    var args = Array.prototype.slice.call(arguments, 1);
    window.ElectronNative.send(channel, JSON.stringify(args));
  }
  window.__electronEmit = function (channel, payload) {
    var args = parse(payload);
    var list = listeners[channel] || [];
    for (var index = 0; index < list.length; index++) {
      list[index].apply(null, [{ channel: channel }].concat(args));
    }
  };
  var ipcRenderer = {
    invoke: function (channel) {
      var args = Array.prototype.slice.call(arguments, 1);
      return Promise.resolve(invoke.apply(null, [channel].concat(args)));
    },
    send: function (channel) {
      var args = Array.prototype.slice.call(arguments, 1);
      send.apply(null, [channel].concat(args));
    },
    on: function (channel, listener) {
      listeners[channel] = listeners[channel] || [];
      listeners[channel].push(listener);
    }
  };
  window.electron = {
    ipcRenderer: ipcRenderer,
    app: {
      getVersion: function () { return invoke("app:version").version; },
      getInfo: function () { return invoke("app:version"); },
      getPath: function (name) { return invoke("app:path", name).path; },
      quit: function () { send("app:quit"); }
    },
    fs: {
      readFile: function (name) { return invoke("fs:read", name); },
      writeFile: function (name, data) { return invoke("fs:write", name, data); },
      readdir: function (name) { return invoke("fs:list", name); }
    },
    shell: {
      openExternal: function (url) { send("shell:openExternal", url); }
    },
    dialog: {
      showMessage: function (title, message) { send("dialog:message", title, message); }
    }
  };
})();
