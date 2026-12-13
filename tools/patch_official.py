import re
import sys

path = sys.argv[1]
data = open(path, encoding="utf-8", errors="ignore").read()

original = data

data = data.replace(
    "/[\\p{Emoji}--\\p{Emoji_Presentation}](?!\\p{Emoji_Modifier})/gv",
    "/[\\p{Emoji}](?!\\p{Emoji_Modifier})/gu"
)

risky = {
    "v_flag_regex": len(re.findall(r"/[^/\n]{1,80}/[a-z]*v[a-z]*[;,)\]]", data)),
    "Object_groupBy": data.count("Object.groupBy"),
    "Map_groupBy": data.count("Map.groupBy"),
    "Array_fromAsync": data.count("Array.fromAsync"),
    "Promise_withResolvers": data.count("withResolvers"),
    "regexp_escape": data.count("RegExp.escape"),
    "using_decl": data.count("using "),
}

open(path, "w", encoding="utf-8").write(data)
print("patched", len(original) - len(data), "bytes removed")
for key, value in risky.items():
    print(key, value)
