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

metrics = ("INSTRUCTION", "LINE", "BRANCH")

coverage_totals = {
    metric: [0, 0] for metric in metrics
}

missing_coverage = []

lines.extend([
    "",
    "## Code Coverage",
    "",
    "| Module | Instructions | Lines | Branches |",
    "|---|---:|---:|---:|"
])


def coverage_row(module, counters):
    values = []

    for metric in metrics:
        covered, missed = counters[metric]
        total = covered + missed

        values.append(
            f"{covered / total:.1%}" if total else "N/A"
        )

    return "| " + " | ".join([module, *values]) + " |"


for module in modules:
    report = Path(module) / "target/site/jacoco/jacoco.xml"

    if not report.exists():
        lines.append(f"| {module} | — | — | — |")
        missing_coverage.append(module)
        continue

    root = ET.parse(report).getroot()

    counts = {
        metric: [0, 0] for metric in metrics
    }

    for counter in root.findall("counter"):
        metric = counter.get("type")

        if metric in counts:
            covered = int(counter.get("covered", "0"))
            missed = int(counter.get("missed", "0"))

            counts[metric] = [covered, missed]

            coverage_totals[metric][0] += covered
            coverage_totals[metric][1] += missed

    lines.append(coverage_row(module, counts))

total_label = "**Total**" if not missing_coverage else "**Partial total**"

lines.append(coverage_row(total_label, coverage_totals))

if missing_coverage:
    lines.extend([
        "",
        "No coverage reports found for: "
        + ", ".join(missing_coverage)
    ])

with open(os.environ["GITHUB_STEP_SUMMARY"], "a", encoding="utf-8") as summary:
    summary.write("\n".join(lines) + "\n")