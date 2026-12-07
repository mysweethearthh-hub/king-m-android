#!/usr/bin/env python3
"""Check the latest GitHub Actions runs for king-m-android (read-only).

Uses the stored PAT file (600 perms) the same way github_direct.py does.
Never prints the token. Usage: python3 tools/check-actions.py
"""
import json
import os
import sys
import urllib.request

sys.path.insert(0, "/home/hatch/workspace/custom-connectors/custom.github-direct/bin")
from github_direct import load_token

OWNER = "mysweethearthh-hub"
REPO = "king-m-android"
TOKEN_FILE = "/home/hatch/workspace/custom-connectors/custom.github-direct/.github_pat"


def api(path):
    token = load_token(TOKEN_FILE)
    req = urllib.request.Request(
        f"https://api.github.com{path}",
        headers={
            "Authorization": f"Bearer {token}",
            "Accept": "application/vnd.github+json",
            "User-Agent": "kingm-actions-check",
        },
    )
    with urllib.request.urlopen(req, timeout=30) as resp:
        return json.loads(resp.read())


runs = api(f"/repos/{OWNER}/{REPO}/actions/runs?per_page=3").get("workflow_runs", [])
if not runs:
    print("NO RUNS YET")
    sys.exit(0)
for r in runs:
    print(
        f"run_id={r['id']} status={r['status']} conclusion={r.get('conclusion')} "
        f"branch={r['head_branch']} sha={r['head_sha'][:7]} "
        f"url={r['html_url']}"
    )
    if r["status"] == "completed" and r.get("conclusion") == "success":
        arts = api(f"/repos/{OWNER}/{REPO}/actions/runs/{r['id']}/artifacts").get(
            "artifacts", []
        )
        for a in arts:
            print(f"  artifact: {a['name']} size={a['size_in_bytes']} expired={a['expired']}")
