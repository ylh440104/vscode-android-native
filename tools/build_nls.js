const fs = require('fs');
const path = require('path');
const vm = require('vm');

const ROOT = 'app/src/main/assets/vscode';
const EXTENSIONS = 'app/src/main/assets/vscode-ext';
const SOURCE = path.join(ROOT, 'out/vs/workbench/workbench.web.main.nls.js');
const METADATA = path.join(ROOT, 'out/nls.metadata.json');
const MODULE = 'vs/workbench/workbench.web.main.nls';

const LOCALES = [
  { locale: 'zh-cn', folder: 'lang-zh-hans' },
  { locale: 'zh-tw', folder: 'lang-zh-hant' }
];

function loadEnglish(sourcePath) {
  const source = fs.readFileSync(sourcePath, 'utf8');
  let captured = null;
  const sandbox = {
    define: function (name, payload) {
      if (name === MODULE) {
        captured = payload;
      }
    }
  };
  vm.runInNewContext(source, sandbox);
  if (!captured) {
    throw new Error('could not evaluate ' + sourcePath);
  }
  return captured;
}

function loadTranslations(folder) {
  const file = path.join(EXTENSIONS, folder, 'translations/main.i18n.json');
  const data = JSON.parse(fs.readFileSync(file, 'utf8'));
  return data.contents || {};
}

function build(messages, keys, contents) {
  const result = {};
  for (const module of Object.keys(messages)) {
    const english = messages[module];
    const moduleKeys = keys[module];
    const translated = contents[module];
    if (!Array.isArray(moduleKeys) || moduleKeys.length !== english.length || !translated) {
      result[module] = english;
      continue;
    }
    result[module] = moduleKeys.map(function (key, index) {
      const value = translated[key];
      return typeof value === 'string' ? value : english[index];
    });
  }
  return result;
}

function main() {
  const messages = loadEnglish(SOURCE);
  const metadata = JSON.parse(fs.readFileSync(METADATA, 'utf8'));
  const keys = metadata.keys || {};
  for (const item of LOCALES) {
    const contents = loadTranslations(item.folder);
    const localized = build(messages, keys, contents);
    const target = path.join(ROOT, 'out/vs/workbench/workbench.web.main.nls.' + item.locale + '.js');
    const body = 'define(' + JSON.stringify(MODULE) + ',' + JSON.stringify(localized) + ');';
    fs.writeFileSync(target, body, 'utf8');
    console.log('wrote ' + target + ' modules=' + Object.keys(localized).length);
  }
}

main();
