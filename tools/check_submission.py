#!/usr/bin/env python3
"""Checks a publish pull request: only the author's own app files, all fields present, sane sizes.
Usage: check_submission.py <pr-author-login> <changed file> ..."""
import json, os, re, sys

author = sys.argv[1].lower()
changed = sys.argv[2:]
root = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
errors = []

ids = set()
for f in changed:
    m = re.match(r"^(submissions/([a-z0-9-]+)\.json|downloads/([a-z0-9-]+)\.zip|icons/([a-z0-9-]+)\.png|screens/([a-z0-9-]+)/[1-5]\.jpg)$", f)
    if not m:
        errors.append(f"not allowed in a publish request: {f}")
        continue
    ids.add(next(g for g in m.groups()[1:] if g))

for i in ids:
    if not i.startswith(author + "-"):
        errors.append(f"'{i}' must start with your GitHub name: {author}-")
    sub = os.path.join(root, "submissions", i + ".json")
    if not os.path.exists(sub):
        errors.append(f"missing submissions/{i}.json")
        continue
    item = json.load(open(sub, encoding="utf-8"))
    if (item.get("publisher") or "").lower() != author:
        errors.append(f"{i}: publisher must be {author}")
    for key in ("id", "name", "description", "category", "zip", "icon"):
        if not item.get(key):
            errors.append(f"{i}: '{key}' is empty")
    if item.get("featured"):
        errors.append(f"{i}: only the KODRIX team can feature an app")
    for ref in [item.get("zip"), item.get("icon")] + list(item.get("screens") or []):
        if ref and not os.path.exists(os.path.join(root, ref)):
            errors.append(f"{i}: file not found: {ref}")
    z = os.path.join(root, item.get("zip") or "")
    if os.path.isfile(z) and os.path.getsize(z) > 25 * 1024 * 1024:
        errors.append(f"{i}: zip is bigger than 25 MB")

# ---- copy check: is this mostly the source code of someone else's app?
import hashlib, zipfile

SOURCE = (".java", ".kt", ".dart", ".js", ".ts")

def code_hashes(path):
    """Content hashes of the real source files in a project zip (tiny files left out)."""
    out = set()
    try:
        with zipfile.ZipFile(path) as z:
            for n in z.namelist():
                if n.endswith(SOURCE) and "/build/" not in n:
                    data = z.read(n)
                    if len(data) >= 400:
                        out.add(hashlib.sha1(b" ".join(data.split())).hexdigest())  # ignore spacing changes
    except (zipfile.BadZipFile, OSError):
        pass
    return out

index = json.load(open(os.path.join(root, "index.json"), encoding="utf-8"))
others = []
for item in index["items"]:
    if (item.get("publisher") or "").lower() == author or not item.get("zip"):
        continue
    p = os.path.join(root, item["zip"])
    if os.path.isfile(p):
        others.append((item.get("name", item["id"]), item.get("publisher") or "KODRIX", code_hashes(p)))

for i in ids:
    sub = os.path.join(root, "submissions", i + ".json")
    if not os.path.exists(sub):
        continue
    mine = code_hashes(os.path.join(root, json.load(open(sub, encoding="utf-8")).get("zip") or ""))
    if len(mine) < 2:
        continue
    for name, owner, theirs in others:
        same = len(mine & theirs)
        if same >= 2 and same / len(mine) >= 0.6:
            errors.append(f"{i}: {same} of {len(mine)} source files are the same as '{name}' by {owner}. "
                          "Publishing someone else's app is not allowed.")

if errors:
    print("\n".join("✗ " + e for e in errors))
    sys.exit(1)
print("✓ looks good:", ", ".join(sorted(ids)) or "nothing to check")
