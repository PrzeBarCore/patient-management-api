import os
import xml.etree.ElementTree as ET
from pathlib import Path

modules = [
    "laboratory-api",
    "order-monitoring-worker",
    "notification-service"
]

keys = ("tests", "failures", "errors", "skipped")
total = dict.fromkeys(keys, 0)

lines = [
    "## Test Results",
    "",
    "| Module | Tests | Passed | Failures | Errors | Skipped |",
    "|---|---:|---:|---:|---:|---:|",
]

missing = []


def row(module, counts):
    tests = counts["tests"]
    failures = counts["failures"]
    errors = counts["errors"]
    skipped = counts["skipped"]

    passed = tests - failures - errors - skipped

    return f"| {module} | {tests} | {passed} | {failures} | {errors} | {skipped} |"


for module in modules:
    reports = list(Path(module).glob(
        "target/surefire-reports/TEST-*.xml"
    ))

    if not reports:
        lines.append(f"| {module} | — | — | — | — | — |")
        missing.append(module)
        continue

    counts = dict.fromkeys(keys, 0)

    for report in reports:
        root = ET.parse(report).getroot()

        for key in keys:
            counts[key] += int(root.get(key, "0"))

    lines.append(row(module, counts))

    for key in keys:
        total[key] += counts[key]

lines.append(row("**Total**", total))

if missing:
    lines.extend([
        "",
        "No test reports found for: " + ", ".join(missing)
    ])

with open(os.environ["GITHUB_STEP_SUMMARY"], "a", encoding="utf-8") as summary:
    summary.write("\n".join(lines) + "\n")