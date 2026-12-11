#!/usr/bin/env python3
"""Rebuilds index.json: official items stay as they are, community apps come from submissions/*.json."""
import glob, json, os, sys

root = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
path = os.path.join(root, "index.json")
index = json.load(open(path, encoding="utf-8"))

official = [i for i in index["items"] if not i.get("publisher")]
apps = [i for i in official if i.get("kind") != "plugin"]
plugins = [i for i in official if i.get("kind") == "plugin"]

community = []
for f in sorted(glob.glob(os.path.join(root, "submissions", "*.json"))):
    item = json.load(open(f, encoding="utf-8"))
    if item.get("id") != os.path.basename(f)[:-5]:
        print("skip (id does not match file name):", f)
        continue
    community.append(item)
community.sort(key=lambda i: i.get("updated", ""), reverse=True)

index["items"] = apps + community + plugins
new = json.dumps(index, indent=2, ensure_ascii=False) + "\n"
old = open(path, encoding="utf-8").read()
if new != old:
    open(path, "w", encoding="utf-8").write(new)
    print("index.json updated:", len(community), "community apps")
else:
    print("index.json already up to date")
