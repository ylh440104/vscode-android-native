import json
import os

ROOT = "app/src/main/assets/vscode"
EXTENSIONS = "app/src/main/assets/vscode-ext"
SOURCE = os.path.join(ROOT, "out/vs/workbench/workbench.web.main.nls.js")
MODULE = 'define("vs/workbench/workbench.web.main.nls",'

LOCALES = [
    ("zh-cn", "lang-zh-hans"),
    ("zh-tw", "lang-zh-hant"),
]


def load_english(source_path):
    with open(source_path, encoding="utf-8") as handle:
        text = handle.read()
    start = text.index(MODULE)
    body_start = text.index("{", start)
    body_end = text.rindex("});")
    return text[:body_start], json.loads(text[body_start:body_end])


def translate(messages, pack_folder):
    path = os.path.join(EXTENSIONS, pack_folder, "translations/main.i18n.json")
    with open(path, encoding="utf-8") as handle:
        data = json.load(handle)
    contents = data.get("contents", {})
    result = {}
    for module, strings in messages.items():
        replacement = contents.get(module)
        if isinstance(replacement, list) and len(replacement) == len(strings):
            result[module] = replacement
        else:
            result[module] = strings
    return result


def main():
    head, messages = load_english(SOURCE)
    for locale, folder in LOCALES:
        translated = translate(messages, folder)
        target = os.path.join(
            ROOT, "out/vs/workbench/workbench.web.main.nls." + locale + ".js"
        )
        payload = json.dumps(translated, ensure_ascii=False, separators=(",", ":"))
        with open(target, "w", encoding="utf-8") as handle:
            handle.write(head + payload + ");")
        print("wrote", target, len(translated), "modules")


if __name__ == "__main__":
    main()
