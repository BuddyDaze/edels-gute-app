"""Build the unpacked Chromium extension from the TV app's filter lists."""
import argparse
import json
import re
import shutil
from collections import defaultdict
from pathlib import Path

HERE = Path(__file__).resolve().parent
REPO = HERE.parents[1]
ASSETS = REPO / "app/src/main/assets"
SOURCES = ("site.txt", "site-compat.txt", "easylist.txt", "easyprivacy.txt")
DOMAIN_RULE = re.compile(r"\|\|([a-z0-9][a-z0-9.-]*\.[a-z0-9]+)\^(\$third-party)?$")
# Translate anchored literal URLs and domain/path rules from the narrow project lists.
LOCAL_RULE = re.compile(r"(?:\|https://|\|\|)[a-z0-9][a-z0-9.-]*[/?][a-zA-Z0-9./?=&_%~+\^-]*$")


def build_rules(hosts):
    rules = []
    grouped_domains = defaultdict(set)
    counts = dict.fromkeys(SOURCES, 0)
    for name in SOURCES:
        for raw in (ASSETS / "filters" / name).read_text().splitlines():
            raw = raw.strip()
            allowed = raw.startswith("@@")
            pattern = raw[2:] if allowed else raw
            # The TV app applies site blocks before it looks at compatibility exceptions.
            priority = 3 if name == "site.txt" else 2 if allowed else 1
            if match := DOMAIN_RULE.fullmatch(pattern):
                domain, third_party = match.groups()
                grouped_domains[priority, allowed, bool(third_party)].add(domain)
            elif name.startswith("site") and LOCAL_RULE.fullmatch(pattern):
                rules.append((priority, allowed, {"urlFilter": pattern}))
            else:
                continue
            counts[name] += 1

    for (priority, allowed, third_party), domains in grouped_domains.items():
        domains = sorted(domains)
        for start in range(0, len(domains), 500):
            condition = {"requestDomains": domains[start:start + 500]}
            if third_party:
                condition["domainType"] = "thirdParty"
            rules.append((priority, allowed, condition))

    return [{
        "id": index,
        "priority": priority,
        "action": {"type": "allow" if allowed else "block"},
        "condition": {"topDomains": hosts, "excludedResourceTypes": ["main_frame"], **condition},
    } for index, (priority, allowed, condition) in enumerate(rules, 1)], counts


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("output", type=Path)
    args = parser.parse_args()
    args.output.mkdir(parents=True, exist_ok=True)
    manifest = json.loads((HERE / "manifest.json").read_text())
    hosts = [pattern.removeprefix("https://").removesuffix("/*")
             for pattern in manifest["content_scripts"][0]["matches"]]
    rules, counts = build_rules(hosts)
    for name in ("manifest.json", "worker.js", "bridge.js"):
        shutil.copyfile(HERE / name, args.output / name)
    (args.output / "rules.json").write_text(json.dumps(rules, separators=(",", ":")) + "\n")
    for name in ("easylist-cc-by-sa-3.0.txt", "NOTICE.txt"):
        shutil.copyfile(ASSETS / "licenses" / name, args.output / name)
    shutil.copyfile(HERE / "README.md", args.output / "README.md")
    print(f"{len(rules)} scoped rules from {counts}")


if __name__ == "__main__":
    main()
