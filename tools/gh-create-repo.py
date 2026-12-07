#!/usr/bin/env python3
"""Try to create public repo mysweethearthh-hub/king-m-android using the
connector's own token loader (github_direct.py) — token never printed.

Expected: the fine-grained PAT is scoped to test-apk-build only, so repo
creation will most likely 403. That is fine — the project is complete
locally and repo creation is then murad's step.
"""
import json
import sys
import urllib.error
import urllib.request

sys.path.insert(0, "/home/hatch/workspace/custom-connectors/custom.github-direct/bin")
import github_direct

TOKEN_FILE = "/home/hatch/workspace/custom-connectors/custom.github-direct/.github_pat"

token = github_direct.load_token(token_file=TOKEN_FILE)
payload = json.dumps(
    {
        "name": "king-m-android",
        "description": "KING M AI Assistant — Android app (chat + voice, Groq gpt-oss-120b, Jarvis HUD)",
        "public": True,
        "auto_init": False,
    }
).encode()
req = urllib.request.Request(
    "https://api.github.com/user/repos",
    data=payload,
    headers={
        "Authorization": f"Bearer {token}",
        "Accept": "application/vnd.github+json",
        "X-GitHub-Api-Version": "2022-11-28",
        "User-Agent": "github-direct-cli/1.0",
        "Content-Type": "application/json",
    },
    method="POST",
)
try:
    with urllib.request.urlopen(req, timeout=30) as resp:
        body = json.loads(resp.read())
    print("REPO CREATED:", body.get("html_url"))
except urllib.error.HTTPError as exc:
    body = exc.read().decode("utf-8", "replace")
    print(f"REPO CREATE FAILED: HTTP {exc.code}")
    print(body[:500])
    sys.exit(1)
