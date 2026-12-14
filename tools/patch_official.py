import re
import sys

path = sys.argv[1]
data = open(path, encoding="utf-8", errors="ignore").read()

replacements = [
    (
        "/^(?:\\p{RGI_Emoji}|[\\p{Emoji}&&\\p{Extended_Pictographic}])$/v",
        "/^(?:\\p{Emoji}|\\p{Extended_Pictographic})$/u"
    ),
    (
        "/^\\p{RGI_Emoji}$/v",
        "/^\\p{Emoji}$/u"
    ),
    (
        "/[\\p{Emoji}--\\p{Emoji_Presentation}](?!\\p{Emoji_Modifier})/gv",
        "/[\\p{Emoji}](?!\\p{Emoji_Modifier})/gu"
    ),
    (
        "log(o,e){if(!this._aiCoreOrKey)return;",
        "log(o,e){return;"
    ),
    (
        ".then(e=>{o(e)},e=>{Ne(e),console.error(e)})",
        ".then(e=>{o(e)},e=>{})"
    ),
    (
        '"https://www.vscode-unpkg.net/_lp/"',
        '"https://appassets.androidplatform.net/assets/vscode-official/nls-packs/"'
    ),
]

changed = 0
for old, new in replacements:
    count = data.count(old)
    if count:
        data = data.replace(old, new)
        changed += count
        print("replaced", count, "of", old[:40])

open(path, "w", encoding="utf-8").write(data)

risky = {
    "v_flag_regex": len(re.findall(r"/[^/\n]{1,80}/[a-z]*v[a-z]*[;,)\]]", data)),
    "Object_groupBy": data.count("Object.groupBy"),
    "Map_groupBy": data.count("Map.groupBy"),
    "Array_fromAsync": data.count("Array.fromAsync"),
    "Promise_withResolvers": data.count("withResolvers"),
    "static_block": data.count("static{"),
    "accessor": data.count("accessor "),
}
print("total replaced", changed)
for key, value in risky.items():
    print(key, value)