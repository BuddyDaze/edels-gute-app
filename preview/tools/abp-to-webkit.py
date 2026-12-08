#!/usr/bin/env python3
"""Converts the domain-anchored rules of the bundled Android filter lists into a WebKit content rule list.

Only plain `||host^` / `||host/path^` rules (optionally `$third-party`) are converted. Everything else is skipped
on purpose: WebKit rule lists cannot express the remaining ABP features and a partial port is safer than a wrong one.
Usage: abp-to-webkit.py OUTPUT.json
"""
import json, re, sys
from pathlib import Path

FILTERS = Path(__file__).resolve().parents[2] / "app/src/main/assets/filters"
RULE = re.compile(r"^\|\|([a-z0-9][a-z0-9.-]*[a-z0-9])(/[^^$*|\s]*)?\^?(\$third-party)?$")
rules, seen = [], set()
for name in ("site.txt", "site-compat.txt", "easylist.txt", "easyprivacy.txt"):
    for line in (FILTERS / name).read_text(encoding="utf-8", errors="ignore").splitlines():
        match = RULE.match(line.strip())
        if not match: continue
        host, path, _ = match.groups()
        key = (host, path)
        if key in seen: continue
        seen.add(key)
        pattern = "^https?://([^/]+\\.)?" + re.escape(host) + ("/" + re.escape(path[1:]) if path else "[:/]")
        rules.append({"trigger": {"url-filter": pattern, "load-type": ["third-party"]}, "action": {"type": "block"}})
Path(sys.argv[1]).write_text(json.dumps(rules, separators=(",", ":")))
print(f"{len(rules)} rules")
