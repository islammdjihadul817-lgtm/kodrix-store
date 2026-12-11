#!/usr/bin/env python3
"""
Keeps the store's numbers up to date. Runs in GitHub Actions (needs GITHUB_TOKEN, GITHUB_REPOSITORY).

For every app in index.json:
  1. Download counting: the app's zip is put in a GitHub release "app-<id>"; GitHub counts every
     download of it. The item gets a "download" link to that file.
  2. Likes and reviews: the app gets one issue "Reviews: <id>" (label "reviews").
     A 👍 on the issue = a like. Each comment written by KODRIX = a review ("Rating: N/5" first line).
  3. stats.json: downloads, likes, rating, rating histogram and review count for every app.
"""
import hashlib, json, os, re, sys, urllib.error, urllib.parse, urllib.request

REPO = os.environ["GITHUB_REPOSITORY"]
TOKEN = os.environ["GITHUB_TOKEN"]
API = "https://api.github.com"
UPLOADS = "https://uploads.github.com"
ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
RATING = re.compile(r"Rating:\s*([1-5])\s*/\s*5")


def call(method, url, body=None, raw=None, ctype="application/json"):
    data = raw if raw is not None else (json.dumps(body).encode() if body is not None else None)
    req = urllib.request.Request(url, data=data, method=method)
    req.add_header("Authorization", "Bearer " + TOKEN)
    req.add_header("Accept", "application/vnd.github+json")
    req.add_header("User-Agent", "kodrix-store-sync")
    if data is not None:
        req.add_header("Content-Type", ctype)
    try:
        with urllib.request.urlopen(req) as r:
            text = r.read().decode()
            return r.status, (json.loads(text) if text else None)
    except urllib.error.HTTPError as e:
        text = e.read().decode()
        try:
            return e.code, json.loads(text)
        except ValueError:
            return e.code, text


def paged(url):
    out, page = [], 1
    while True:
        sep = "&" if "?" in url else "?"
        code, items = call("GET", f"{url}{sep}per_page=100&page={page}")
        if code != 200 or not items:
            return out
        out += items
        if len(items) < 100:
            return out
        page += 1


def ensure_label():
    call("POST", f"{API}/repos/{REPO}/labels", {"name": "reviews", "color": "00C8FF", "description": "Likes and reviews of a store app"})


def ensure_release(item, releases):
    """Uploads the app's zip to release app-<id> when it is new or changed. Returns (download url, downloads)."""
    zpath = os.path.join(ROOT, item.get("zip") or "")
    if not item.get("zip") or not os.path.isfile(zpath):
        return None, 0
    data = open(zpath, "rb").read()
    digest = hashlib.sha256(data).hexdigest()[:16]
    tag = "app-" + item["id"]
    name = item["id"] + ".zip"
    rel = releases.get(tag)
    if rel is None:
        code, rel = call("POST", f"{API}/repos/{REPO}/releases", {
            "tag_name": tag, "name": item["name"], "body": f"Download of **{item['name']}** for KODRIX Explore.",
            "make_latest": "false"})
        if code not in (200, 201):
            print("release failed", tag, code, rel)
            return None, 0
        rel["assets"] = []
    asset = next((a for a in rel.get("assets", []) if a["name"] == name), None)
    downloads = asset["download_count"] if asset else 0
    if asset is None or asset.get("label") != digest:
        if asset is not None:
            call("DELETE", f"{API}/repos/{REPO}/releases/assets/{asset['id']}")  # new version: count starts again
        q = urllib.parse.urlencode({"name": name, "label": digest})
        code, asset = call("POST", f"{UPLOADS}/repos/{REPO}/releases/{rel['id']}/assets?{q}", raw=data, ctype="application/zip")
        if code not in (200, 201):
            print("upload failed", tag, code, asset)
            return None, 0
        downloads = 0
    return f"https://github.com/{REPO}/releases/download/{tag}/{name}", downloads


def ensure_issue(item, issues):
    title = "Reviews: " + item["id"]
    issue = issues.get(title)
    if issue is None:
        code, issue = call("POST", f"{API}/repos/{REPO}/issues", {
            "title": title, "labels": ["reviews"],
            "body": f"Likes and reviews of **{item['name']}**.\n\n"
                    "👍 this issue to like the app. Reviews are written from KODRIX Explore."})
        if code not in (200, 201):
            print("issue failed", title, code, issue)
            return None
    return issue


def review_stats(issue):
    comments = paged(f"{API}/repos/{REPO}/issues/{issue['number']}/comments")
    latest = {}  # one rating per person: their newest review counts
    for c in comments:
        m = RATING.search(c.get("body") or "")
        if m:
            latest[c["user"]["login"].lower()] = int(m.group(1))
    hist = [0, 0, 0, 0, 0]
    for r in latest.values():
        hist[r - 1] += 1
    n = len(latest)
    return {"rating": round(sum(latest.values()) / n, 1) if n else 0, "ratings": n, "histogram": hist, "reviews": n}


def main():
    path = os.path.join(ROOT, "index.json")
    index = json.load(open(path, encoding="utf-8"))
    ensure_label()
    releases = {r["tag_name"]: r for r in paged(f"{API}/repos/{REPO}/releases")}
    issues = {i["title"]: i for i in paged(f"{API}/repos/{REPO}/issues?labels=reviews&state=all") if "pull_request" not in i}

    stats = {}
    for item in index["items"]:
        if item.get("kind") == "plugin":
            continue
        url, downloads = ensure_release(item, releases)
        if url:
            item["download"] = url
        issue = ensure_issue(item, issues)
        s = {"downloads": downloads, "likes": 0, "rating": 0, "ratings": 0, "histogram": [0] * 5, "reviews": 0}
        if issue:
            item["reviews"] = issue["number"]
            s["likes"] = (issue.get("reactions") or {}).get("+1", 0)
            s.update(review_stats(issue))
        stats[item["id"]] = s

    new = json.dumps(index, indent=2, ensure_ascii=False) + "\n"
    if new != open(path, encoding="utf-8").read():
        open(path, "w", encoding="utf-8").write(new)
    json.dump({"items": stats}, open(os.path.join(ROOT, "stats.json"), "w", encoding="utf-8"), indent=1)
    print("synced", len(stats), "apps")


if __name__ == "__main__":
    sys.exit(main())
