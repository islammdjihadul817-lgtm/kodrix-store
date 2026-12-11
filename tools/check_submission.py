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

if errors:
    print("\n".join("✗ " + e for e in errors))
    sys.exit(1)
print("✓ looks good:", ", ".join(sorted(ids)) or "nothing to check")
