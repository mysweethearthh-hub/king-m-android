#!/usr/bin/env python3
"""Download the app-debug artifact for the successful king-m-android run.

Uses the stored PAT file the same way github_direct.py does.
Never prints the token. Usage: python3 tools/fetch-apk.py [run_id]
"""
import json
import os
import sys
import urllib.request
import zipfile

sys.path.insert(0, "/home/hatch/workspace/custom-connectors/custom.github-direct/bin")
from github_direct import load_token

OWNER = "mysweethearthh-hub"
REPO = "king-m-android"
TOKEN_FILE = "/home/hatch/workspace/custom-connectors/custom.github-direct/.github_pat"
RUN_ID = sys.argv[1] if len(sys.argv) > 1 else "47748282488"
DEST_DIR = os.path.expanduser("~/workspace/king-m-android")


class NoAuthRedirect(urllib.request.HTTPRedirectHandler):
    """Follow the 302 to blob storage WITHOUT the GitHub PAT.

    The redirect URL already carries a signed token; forwarding the
    Authorization header makes the storage host return 401.
    """

    def redirect_request(self, req, fp, code, msg, headers, newurl):
        new_req = super().redirect_request(req, fp, code, msg, headers, newurl)
        if new_req is not None:
            for key in list(new_req.headers):
                if key.lower() == "authorization":
                    del new_req.headers[key]
        return new_req


_OPENER = urllib.request.build_opener(NoAuthRedirect())


def api_bytes(path, accept="application/vnd.github+json"):
    token = load_token(TOKEN_FILE)
    req = urllib.request.Request(
        f"https://api.github.com{path}",
        headers={
            "Authorization": f"Bearer {token}",
            "Accept": accept,
            "User-Agent": "kingm-apk-fetch",
        },
    )
    with _OPENER.open(req, timeout=120) as resp:
        return resp.read()


arts = json.loads(
    api_bytes(f"/repos/{OWNER}/{REPO}/actions/runs/{RUN_ID}/artifacts")
).get("artifacts", [])
debug = next((a for a in arts if a["name"] == "app-debug"), None)
if debug is None:
    print("NO app-debug ARTIFACT")
    print("artifacts:", [a["name"] for a in arts])
    sys.exit(1)

print(f"artifact id={debug['id']} name={debug['name']} size={debug['size_in_bytes']}")
zip_path = os.path.join(DEST_DIR, "app-debug.zip")
data = api_bytes(f"/repos/{OWNER}/{REPO}/actions/artifacts/{debug['id']}/zip")
with open(zip_path, "wb") as f:
    f.write(data)
print(f"saved {zip_path} bytes={len(data)}")

with zipfile.ZipFile(zip_path) as z:
    names = z.namelist()
    print("zip contents:", names)
    z.extractall(DEST_DIR)
print("extracted to", DEST_DIR)
