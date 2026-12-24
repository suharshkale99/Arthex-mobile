#!/usr/bin/env python3
"""Query OSV for exact resolved Maven artifacts. Zero known advisories is not proof of security."""
import json
import pathlib
import time
import urllib.request
import urllib.error

root = pathlib.Path("audit")
inventory = json.loads((root / "dependencies.json").read_text())
findings = []
for scope, components in inventory.items():
    if not components:
        raise SystemExit("No resolved dependencies for " + scope)
    for offset in range(0, len(components), 100):
        part = components[offset:offset + 100]
        body = {"queries": [{"package": {"ecosystem": "Maven", "name": p["group"] + ":" + p["name"]}, "version": p["version"]} for p in part]}
        request = urllib.request.Request("https://api.osv.dev/v1/querybatch", data=json.dumps(body).encode(), headers={"Content-Type": "application/json"}, method="POST")
        for attempt in range(3):
            try:
                with urllib.request.urlopen(request, timeout=30) as response:
                    data = json.load(response)
                break
            except (urllib.error.URLError, TimeoutError) as exc:
                if attempt == 2:
                    raise SystemExit("OSV audit unavailable; not a clean result") from exc
                time.sleep(5 * (attempt+1))
        results = data.get("results")
        if not isinstance(results, list) or len(results) != len(part):
            raise SystemExit("Unexpected OSV response; audit inconclusive")
        for component, result in zip(part, results):
            if result.get("next_page_token"):
                raise SystemExit("OSV response paginated; audit incomplete")
            for item in result.get("vulns", []):
                findings.append({"scope": scope, **component, "advisory": item["id"]})
report = {"scope_counts": {k: len(v) for k, v in inventory.items()}, "findings": findings, "limitations": "Maven release runtime and debug unit-test dependencies only. Excludes SDK/platform, Gradle plugins, actions and unknown advisories."}
(root / "osv-report.json").write_text(json.dumps(report, indent=2))
print(json.dumps(report, indent=2))
if any(x["scope"] == "releaseRuntimeClasspath" for x in findings):
    raise SystemExit("Known runtime advisory; signing blocked")
