# SPDX-License-Identifier: MIT
"""Read an OSV-Scanner JSON scan (`osv-scanner scan source --format json`) and find the updates
that fix its advisories.

The functions are pure. Affected ranges follow https://ossf.github.io/osv-schema/#affected-fields.
"""

import re
from pathlib import PurePosixPath

MISE_LOCK = re.compile(r"\.mise/locks/(?P<dir>[^/]+)/(?P<version>[^/]+)/")
NPM_LOCK = "viewer/pnpm-lock.yaml"


def _relative(path, root):
    try:
        return PurePosixPath(path).relative_to(root).as_posix()
    except ValueError:
        return path


def occurrences(scan, root):
    """Return one occurrence for each group of a package in a source, with paths relative to root.

    The ids are the group's ids and the aliases of its records. The affected entries are those of
    the group's records that name the package in its ecosystem.
    """
    found = []
    for result in scan.get("results") or []:
        source = _relative(result.get("source", {}).get("path", ""), root)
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
                        "affected": affected,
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


def security_fixes(occurrences, changes, pins, numbers):
    """Return, for each change (ecosystem, name, old, new) that fixes advisories, their sorted ids.

    A change fixes an occurrence when the occurrence's pin is the change's old version and the new
    version is confirmed not affected.
    """
    fixes = {}
    for change in map(tuple, changes):
        for occurrence in occurrences:
            if pin_of(occurrence, pins) == change[:3] and (
                still_affected(change[3], occurrence, numbers) is False
            ):
                fixes[change] = sorted({*fixes.get(change, []), *occurrence["ids"]})
    return fixes
