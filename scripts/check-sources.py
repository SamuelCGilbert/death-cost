#!/usr/bin/env python3
# Copyright (c) 2026, SamuelCGilbert. BSD 2-Clause, see LICENSE.
"""Checks whether the sources behind Death Cost's rules have changed since they were last reviewed.

Sources (pinned in sources.json):
  - OSRS Wiki pages: latest revision id of each page.
  - The game's own client scripts (decompiled per cache update in Joshua-F/osrs-dumps): git blob sha.
  - Other GitHub files the plugin relies on ("owner/repo:path"), e.g. Shortest Path's plugin-message API
    document and its respawn data: git blob sha.

Usage:
  scripts/check-sources.py            report changes; exit 1 if anything changed
  scripts/check-sources.py --update   pin the current versions (after the rules have been reviewed)
  scripts/check-sources.py --markdown write the report as Markdown (for the GitHub issue)
"""
import json
import os
import sys
import urllib.parse
import urllib.request

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
PINS = os.path.join(ROOT, "sources.json")
WIKI_API = "https://oldschool.runescape.wiki/api.php"
DUMPS = "Joshua-F/osrs-dumps"
UA = "death-cost-source-check/1.0 (+https://github.com/SamuelCGilbert/death-cost)"


def get_json(url, headers=None):
    req = urllib.request.Request(url, headers={"User-Agent": UA, **(headers or {})})
    with urllib.request.urlopen(req, timeout=30) as r:
        return json.load(r)


def wiki_revisions(titles):
    out = {}
    for i in range(0, len(titles), 50):
        q = urllib.parse.urlencode({
            "action": "query", "prop": "revisions", "rvprop": "ids|timestamp", "format": "json",
            "formatversion": "2", "titles": "|".join(titles[i:i + 50]),
        })
        data = get_json(WIKI_API + "?" + q)
        normalized = {n["to"]: n["from"] for n in data["query"].get("normalized", [])}
        for page in data["query"]["pages"]:
            title = normalized.get(page["title"], page["title"])
            if page.get("missing"):
                out[title] = None
            else:
                rev = page["revisions"][0]
                out[title] = {"revid": rev["revid"], "timestamp": rev["timestamp"]}
    return out


def blob_sha(repo, path):
    headers = {"Accept": "application/vnd.github+json"}
    token = os.environ.get("GITHUB_TOKEN")
    if token:
        headers["Authorization"] = "Bearer " + token
    url = "https://api.github.com/repos/%s/contents/%s" % (repo, urllib.parse.quote(path))
    return get_json(url, headers)["sha"]


def script_sha(path):
    return blob_sha(DUMPS, path)


def main():
    args = set(sys.argv[1:])
    with open(PINS) as f:
        pins = json.load(f)

    changes = []
    current_wiki = wiki_revisions(list(pins["wiki"].keys()))
    for title, pinned in pins["wiki"].items():
        now = current_wiki.get(title)
        if now is None:
            changes.append("- Wiki page **%s** is missing or was renamed." % title)
        elif now["revid"] != pinned:
            changes.append("- Wiki page **%s** changed (%s): https://oldschool.runescape.wiki/w/Special:Diff/%s/%s"
                           % (title, now["timestamp"][:10], pinned, now["revid"]))
            pins["wiki"][title] = now["revid"]

    for path, pinned in pins["scripts"].items():
        now = script_sha(path)
        if now != pinned:
            changes.append("- Game script **%s** changed: https://github.com/%s/commits/master/%s"
                           % (path, DUMPS, urllib.parse.quote(path)))
            pins["scripts"][path] = now

    for key, pinned in pins.get("github", {}).items():
        repo, path = key.split(":", 1)
        now = blob_sha(repo, path)
        if now != pinned:
            changes.append("- File **%s** in %s changed: https://github.com/%s/commits/HEAD/%s"
                           % (path, repo, repo, urllib.parse.quote(path)))
            pins["github"][key] = now

    if "--update" in args:
        with open(PINS, "w") as f:
            json.dump(pins, f, indent=2, sort_keys=False)
            f.write("\n")
        print("Pinned %d wiki pages, %d scripts and %d other files."
              % (len(pins["wiki"]), len(pins["scripts"]), len(pins.get("github", {}))))
        return 0

    if not changes:
        print("No source changes since the last review.")
        return 0
    if "--markdown" in args:
        print("These sources behind Death Cost's rules changed since they were last reviewed. Check each diff "
              "for rule changes (fees, discounts, kept/lost items, repair costs, retrieval services, safe deaths, "
              "where graves land, Shortest Path's message API), "
              "update the code and tests, then run `scripts/check-sources.py --update` and commit `sources.json`.\n")
    print("\n".join(changes))
    return 1


if __name__ == "__main__":
    sys.exit(main())
