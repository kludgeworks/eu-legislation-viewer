# SPDX-License-Identifier: MIT
"""Read an OSV-Scanner scan (`mise run lint:deps --json`) and find which updates fix its advisories.

The functions are pure: only `load` reads a file. Affected ranges follow
https://ossf.github.io/osv-schema/#affected-fields.
"""

import json
import re
from pathlib import Path

MISE_LOCK = re.compile(r"\.mise/locks/(?P<dir>[^/]+)/(?P<version>[^/]+)/")
NPM_LOCK = "viewer/pnpm-lock.yaml"
LEADING_RELEASE = re.compile(r"[0-9]+(?:\.[0-9]+)*")


class ScanError(ValueError):
    """The file is not a scan that can be read."""


def load(path):
    """Return the scan in the file, or raise ScanError with the cause."""
    try:
        scan = json.loads(Path(path).read_text())
    except (OSError, ValueError) as error:
        raise ScanError(f"cannot read the scan {path}: {error}") from error
    if not isinstance(scan, dict) or not isinstance(scan.get("results"), list):
        raise ScanError(f"the scan {path} is not a JSON object with a results array")
    return scan


def _display_key(version):
    match = LEADING_RELEASE.match(version or "")
    return tuple(map(int, match.group().split("."))) if match else None


def _lowest_fixed_above(version, affected):
    current = _display_key(version)
    fixes = [
        event["fixed"]
        for entry in affected
        for rng in entry.get("ranges", [])
        for event in rng.get("events", [])
        if "fixed" in event
    ]
    above = [f for f in fixes if current and _display_key(f) and _display_key(f) > current]
    return min(above, key=_display_key) if above else None


def occurrences(scan):
    """Return one occurrence for each group of a package in a source."""
    found = []
    for result in scan.get("results", []):
        source = result.get("source", {}).get("path", "")
        for found_package in result.get("packages") or []:
            package = found_package["package"]
            records = {r["id"]: r for r in found_package.get("vulnerabilities") or []}
            for group in found_package.get("groups") or []:
                group_records = [records[i] for i in sorted(group["ids"]) if i in records]
                ids = set(group["ids"])
                for record in group_records:
                    ids.add(record["id"])
                    ids.update(record.get("aliases") or [])
                affected = [
                    entry
                    for record in group_records
                    for entry in record.get("affected") or []
                    if entry.get("package", {}).get("name") == package["name"]
                    and entry.get("package", {}).get("ecosystem") == package["ecosystem"]
                ]
                found.append(
                    {
                        "ids": sorted(ids),
                        "package": package["name"],
                        "version": package["version"],
                        "ecosystem": package["ecosystem"],
                        "source": source,
                        "summary": next(
                            (r["summary"] for r in group_records if r.get("summary")), ""
                        ),
                        "affected": affected,
                        "fixed": _lowest_fixed_above(package["version"], affected),
                    }
                )
    return found


def _in_range(target, rng, numbers):
    """Return True or False for a range of type ECOSYSTEM or SEMVER, or None when unknown."""
    if rng.get("type") not in ("ECOSYSTEM", "SEMVER"):
        return None
    events = rng.get("events", [])
    if any("limit" in event for event in events):
        return None
    try:
        ordered = sorted(
            (numbers(value) if value != "0" else (), kind)
            for event in events
            for kind, value in event.items()
        )
    except ValueError:
        return None
    affected = False
    for version, kind in ordered:
        if kind == "introduced" and target >= version:
            affected = True
        elif (kind == "fixed" and target >= version) or (
            kind == "last_affected" and target > version
        ):
            affected = False
    return affected


def still_affected(target, occurrence, numbers):
    """Return True when an advisory affects version target, False when not, None when unknown."""
    if not occurrence["affected"]:
        return None
    if any(target in entry.get("versions", []) for entry in occurrence["affected"]):
        return True
    try:
        version = numbers(target)
    except ValueError:
        return None
    unknown = False
    for entry in occurrence["affected"]:
        for rng in entry.get("ranges", []):
            inside = _in_range(version, rng, numbers)
            if inside:
                return True
            unknown = unknown or inside is None
    return None if unknown else False


def _mise_tool(source, pins):
    match = MISE_LOCK.match(source)
    if not match:
        return None
    return next(
        (pin for pin in pins if pin[0] == "mise" and pin[1].replace(":", "-") == match["dir"]),
        None,
    )


def pin_of(occurrence, pins):
    """Return the pin (ecosystem, name, version) of the vulnerable package, or None."""
    name, version = occurrence["package"], occurrence["version"]
    if occurrence["ecosystem"] == "Maven":
        pin = ("bazel", name, version)
    elif occurrence["ecosystem"] == "npm" and occurrence["source"] == NPM_LOCK:
        pin = ("npm", name, version)
    else:
        tool = _mise_tool(occurrence["source"], pins)
        own = tool and tool[1].rsplit(":", 1)[-1] == name and tool[2] == version
        return tool if own else None
    return pin if pin in pins else None


def _unfixed_reason(occurrence, pin, changes, pins, judge):
    if pin is None:
        tool = _mise_tool(occurrence["source"], pins)
        return f"a dependency of {tool[1] if tool else occurrence['source']}, not a pinned version"
    own = [change for change in changes if tuple(change[:3]) == pin]
    if not own:
        fixed = occurrence["fixed"] or "none published"
        return f"no update is offered (fixed version: {fixed})"
    waiting = [change for change in own if judge(change) is False]
    if waiting:
        return f"a fix is offered ({pin[1]} {waiting[0][3]}), waiting for a free major update slot"
    newest = own[-1]
    if judge(newest):
        return f"the offered update {newest[3]} is still affected"
    return f"cannot confirm that the offered update {newest[3]} is fixed"


def classify(occurrences, selected_changes, offered_changes, pins, numbers):
    """Return the ids that each selected change fixes, and the occurrences that none fixes."""
    security = {}
    unfixed = []
    changes = sorted(
        {tuple(c) for c in [*offered_changes, *selected_changes]},
        key=lambda change: (change[:3], _display_key(change[3]) or (), change[3]),
    )
    selected = {tuple(c) for c in selected_changes}
    for occurrence in occurrences:
        pin = pin_of(occurrence, pins)

        def judge(change, occurrence=occurrence):
            return still_affected(change[3], occurrence, numbers)

        fixes = [c for c in changes if c in selected and c[:3] == pin and judge(c) is False]
        for change in fixes:
            security[change] = sorted({*security.get(change, []), *occurrence["ids"]})
        if not fixes:
            why = _unfixed_reason(occurrence, pin, changes, pins, judge)
            unfixed.append({**occurrence, "why": why})
    return security, unfixed


def _advisory_ids(ids):
    return sorted(ids, key=lambda i: (not i.startswith("GHSA-"), i))


def report(occurrences, unfixed):
    """Return the report of the scan: every id present, and the advisories that no update fixes."""
    groups = []
    for occurrence in unfixed:
        joined = [g for g in groups if g["ids"] & set(occurrence["ids"])]
        merged = {"ids": set(occurrence["ids"]), "occurrences": [occurrence]}
        for group in joined:
            groups.remove(group)
            merged["ids"] |= group["ids"]
            merged["occurrences"] += group["occurrences"]
        groups.append(merged)
    advisories = []
    for group in groups:
        found = sorted(
            group["occurrences"], key=lambda o: (o["source"], o["package"], o["version"])
        )
        advisories.append(
            {
                "ids": _advisory_ids(group["ids"]),
                "summary": next((o["summary"] for o in found if o["summary"]), ""),
                "occurrences": [
                    {key: o[key] for key in ("package", "version", "ecosystem", "source")}
                    | {"fixed": o["fixed"], "why": o["why"]}
                    for o in found
                ],
            }
        )
    return {
        "scanned": True,
        "present": sorted({i for o in occurrences for i in o["ids"]}),
        "unfixed": sorted(advisories, key=lambda a: a["ids"]),
    }


def not_scanned():
    return {"scanned": False, "present": [], "unfixed": []}
