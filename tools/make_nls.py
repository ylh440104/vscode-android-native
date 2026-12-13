import json
import sys

english_path, translations_path, output_path, language = sys.argv[1:5]

source = open(english_path, encoding="utf-8").read()
start = source.index("[")
end = source.rindex("]") + 1
messages = json.loads(source[start:end])

pack = json.load(open(translations_path, encoding="utf-8"))
contents = pack.get("contents", {})

table = {}
for module, entries in contents.items():
    if not isinstance(entries, dict):
        continue
    for original, translation in entries.items():
        if original not in table and isinstance(translation, str) and translation:
            table[original] = translation

translated = []
changed = 0
for message in messages:
    value = table.get(message)
    if value is not None and value != message:
        translated.append(value)
        changed += 1
    else:
        translated.append(message)

header = "/* Microsoft language pack */\n"
payload = header + "globalThis._VSCODE_NLS_MESSAGES = " + json.dumps(translated, ensure_ascii=False, separators=(",", ":")) + ";\n"
payload += "globalThis._VSCODE_NLS_LANGUAGE = " + json.dumps(language) + ";\n"
open(output_path, "w", encoding="utf-8").write(payload)
print("translated", changed, "of", len(messages), "->", output_path)
