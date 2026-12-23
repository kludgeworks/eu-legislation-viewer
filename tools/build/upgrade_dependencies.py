# SPDX-License-Identifier: MIT
# MISE description="Plan updates to mise tools, npm packages, Bazel dependencies and GitHub Actions, or apply a selected plan"
"""The plan command reads open PR branch names and emits a GitHub Actions job matrix.
The apply command updates the selected pins and refreshes their lockfiles in this checkout.
"""

import argparse
import calendar
import hashlib
import json
import operator
import os
import re
import subprocess
import sys
import time
from fnmatch import fnmatchcase
from functools import cache
from pathlib import Path
from urllib.error import HTTPError
from urllib.parse import quote
from urllib.request import Request, urlopen
from xml.etree import ElementTree  # nosemgrep: python.lang.security.use-defused-xml.use-defused-xml

# Node tracks Bazel, hk and oxlint track config URLs, and Java tracks Temurin 25.
COORDINATED_TOOLS = {"node", "hk", "oxlint", "java"}
RELEASE = re.compile(r"[0-9]+(?:\.[0-9]+){0,2}")
MINOR_PREFIX = "automation/dependencies-minor/"
MINOR_BRANCH = "automation/dependencies-minor"
MAJOR_PREFIX = "automation/dependencies-major/"
SOURCE_TITLES = {
    "bazel": "Bazel",
    "maven": "Maven",
    "mise": "mise",
    "npm": "npm",
    "pipx": "pipx",
    "actions": "GitHub Actions",
}
SKIPS_FILE = Path("tools/build/dependency-skips.toml")
MAVEN_LOCK = Path("tools/build/maven_install.json")
# mise finds its config and lock in the repository root
MISE_CONFIG = "mise.toml"
MISE_LOCK = "mise.lock"
# the pnpm project (package.json, its lock and pnpm-workspace.yaml) is in viewer/, beside its scripts
NPM_DIR = "viewer"
NPM_MANIFEST = f"{NPM_DIR}/package.json"
NPM_LOCK = f"{NPM_DIR}/pnpm-lock.yaml"
SKIP_KEYS = {"artifact", "versions", "reason"}
COMPARATORS = {">=": operator.ge, ">": operator.gt, "<=": operator.le, "<": operator.lt}
SKIP_TERM = re.compile(r"(?P<op>>=|<=|>|<)?\s*(?P<version>[0-9]+(?:\.[0-9]+){0,2})")
CONTRIB = "tech.picnic.error-prone-support:error-prone-contrib"
# Match direct bazel_dep declarations and explicit Maven pins only.
BAZEL_PINS = re.compile(
    r'^(?:bazel_dep\(name = "(?P<module>[\w.-]+)", version = "'
    r'|[ \t]*"(?P<maven>[\w.-]+:[\w.-]+):)(?P<version>[^"\s:]+)(?=")',
    re.MULTILINE,
)


# The repository uses one SHA-pinned uses: reference per line with an exact release tag.
ACTION_PIN = re.compile(
    r"^(?P<uses>[ \t]*(?:-[ \t]+)?uses:[ \t]*(?P<repo>[\w.-]+/[\w.-]+)(?:/[\w./-]+)?@)"
    r"[0-9a-f]{40}[ \t]+#[ \t]*v?(?P<version>[0-9]+\.[0-9]+\.[0-9]+)[ \t]*$",
    re.MULTILINE,
)


def action_files():
    root = Path(".github")
    return sorted(
        p
        for p in [*root.glob("workflows/*"), *root.glob("actions/**/action.y*ml")]
        if p.suffix in (".yml", ".yaml") and p.is_file()
    )


@cache
def action_tags(repo):
    tags = subprocess.check_output(
        [
            "gh",
            "api",
            "--paginate",
            f"repos/{repo}/releases?per_page=100",
            "--jq",
            ".[] | select(.draft == false and .prerelease == false) | .tag_name",
        ],
        text=True,
    ).splitlines()
    return {tag.removeprefix("v"): tag for tag in tags if re.fullmatch(r"v?\d+\.\d+\.\d+", tag)}


def upgrade_actions(changes):
    targets = {(repo, old): new for kind, repo, old, new in changes if kind == "action"}
    if not targets:
        return
    seen = set()
    paths = []

    def replace(match):
        key = (match["repo"], match["version"])
        if key not in targets:
            return match[0]
        seen.add(key)
        tag = action_tags(match["repo"])[targets[key]]
        return match["uses"] + tag

    for path in action_files():
        before = path.read_text()
        after = ACTION_PIN.sub(replace, before)
        if after != before:
            path.write_text(after)
            paths.append(path)
    if seen != targets.keys():
        raise ValueError("Stale GitHub Actions pins")

    # Resolve only the selected release tags, including repeated uses in composite actions.
    diff = subprocess.check_output(["git", "diff", "--", *paths])
    subprocess.run(["pinact", "run", "--diff-file", "-", *paths], input=diff, check=True)
    subprocess.run(["pinact", "run", "--fix=false", "--no-api", *paths], check=True)


def numbers(version):
    return tuple(map(int, version.split("."))) + (0,) * (2 - version.count("."))


def parse_skip_versions(entry):
    """Return, for each version of a skip entry, its comparators as (operator, version) pairs.

    "6.1.0" is an exact version. ">=6.1.0, <6.1.1" is a range: all its comparators must match.
    """
    label = f"skip for {entry['artifact']}"
    parsed = []
    for text in entry["versions"]:
        terms = [SKIP_TERM.fullmatch(term.strip()) for term in text.split(",")]
        if not all(terms) or (len(terms) > 1 and not all(t["op"] for t in terms)):
            raise ValueError(f"{label}: cannot read version {text!r}")
        parsed.append([(t["op"] or "==", numbers(t["version"])) for t in terms])
    return parsed


def load_skips(path=SKIPS_FILE):
    """Read the versions that the updater must never offer; every entry needs a reason."""
    if not path.is_file():
        return []
    import tomllib

    entries = tomllib.loads(path.read_text()).get("skip", [])
    for entry in entries:
        label = f"{path}: skip for {entry.get('artifact', '?')}"
        if unknown := set(entry) - SKIP_KEYS:
            raise ValueError(f"{label}: unknown keys {sorted(unknown)}")
        for key in ("artifact", "reason"):
            if not isinstance(entry.get(key), str) or not entry[key].strip():
                raise ValueError(f"{label}: needs a non-empty {key}")
        versions = entry.get("versions")
        if not isinstance(versions, list) or not versions or not all(map(_is_text, versions)):
            raise ValueError(f"{label}: needs versions, a list of strings")
        entry["terms"] = parse_skip_versions(entry)
    return entries


def _is_text(value):
    return isinstance(value, str)


def _term_matches(op, bound, version):
    return numbers(version) == bound if op == "==" else COMPARATORS[op](numbers(version), bound)


def skip_for(skips, name, version):
    """Return the skip entry that bans name@version, or None."""
    return next(
        (
            entry
            for entry in skips
            if entry["artifact"] == name
            and any(all(_term_matches(op, b, version) for op, b in t) for t in entry["terms"])
        ),
        None,
    )


def skip_notes(entry, banned, currents):
    """Return the summary lines of an entry: its newest banned release, and whether it is stale."""
    notes = []
    if banned:
        notes.append((f"{entry['artifact']}@{max(banned, key=numbers)}", entry["reason"]))
    if currents and all(skip_is_stale(entry, c) for c in currents):
        notes.append((entry["artifact"], f"entry can be removed from {SKIPS_FILE}"))
    return notes


def skip_is_stale(entry, current):
    """Return True when the pin is above every version that the entry bans."""

    def above(terms):
        uppers = [(op, b) for op, b in terms if op in ("==", "<", "<=")]
        return bool(uppers) and any(current >= b if op == "<" else current > b for op, b in uppers)

    return all(above(terms) for terms in entry["terms"])


def mise_tools():
    import tomllib

    tools = tomllib.loads(Path(MISE_CONFIG).read_text())["tools"]
    return {name: pin if isinstance(pin, str) else pin["version"] for name, pin in tools.items()}


def npm_packages():
    manifest = Path(NPM_MANIFEST)
    if not manifest.is_file():
        return {}
    data = json.loads(manifest.read_text())
    packages = {}
    for section in ("dependencies", "devDependencies"):
        packages.update(data.get(section, {}))
    return packages


def bazel_name(match):
    return match["module"] or match["maven"]


@cache
def npm_release_policy():
    def config(key):
        raw = subprocess.check_output(
            ["pnpm", "config", "get", key, "--json"], cwd=NPM_DIR, text=True
        ).strip()
        return json.loads(raw) if raw else None

    return (config("minimumReleaseAge") or 0), tuple(config("minimumReleaseAgeExclude") or ())


def _name_excluded(name, patterns):
    """Return True when a pattern without a version suffix excludes every version of name."""
    return any(
        "@" not in pattern.lstrip("@") and fnmatchcase(name, pattern) for pattern in patterns
    )


def _release_age_excluded(name, version, patterns):
    """Return True when name or name@version matches a minimumReleaseAgeExclude pattern."""
    return _name_excluded(name, patterns) or any(
        "@" in pattern.lstrip("@") and fnmatchcase(f"{name}@{version}", pattern)
        for pattern in patterns
    )


def _released_before(timestamp, cutoff):
    # Bazel's macOS bats sandbox runs /usr/bin/python3 (3.9), whose fromisoformat rejects "Z".
    return (
        bool(timestamp)
        and calendar.timegm(time.strptime(timestamp[:19], "%Y-%m-%dT%H:%M:%S")) <= cutoff
    )


def maven_releases(name):
    """Return the versions of the first repository of maven.install that has the artifact."""
    group, artifact = name.split(":")
    path = f"{group.replace('.', '/')}/{artifact}/maven-metadata.xml"
    # The lock records the repositories in the order of maven.install.
    for repository in json.loads(MAVEN_LOCK.read_text())["repositories"]:
        url = f"{repository.rstrip('/')}/{path}"
        try:
            # nosemgrep: python.lang.security.audit.dynamic-urllib-use-detected.dynamic-urllib-use-detected
            with urlopen(url, timeout=30) as response:
                # nosemgrep: python.lang.security.use-defused-xml-parse.use-defused-xml-parse
                tree = ElementTree.parse(response)
                return [v.text for v in tree.findall("versioning/versions/version")]
        except HTTPError as error:
            if error.code != 404:
                raise
    print(f"{name}: no repository of {MAVEN_LOCK} has it: no update is offered", file=sys.stderr)
    return []


@cache
def releases(ecosystem, name):
    if ecosystem == "action":
        return action_tags(name)
    if ecosystem == "mise":
        result = subprocess.check_output(["mise", "ls-remote", name], text=True)
        return result.splitlines()
    if ecosystem == "npm":
        min_age, excluded = npm_release_policy()
        use_age = min_age > 0 and not _name_excluded(name, excluded)
        # Abbreviated metadata (vnd.npm.install-v1+json) omits "time", so drop Accept when age is checked.
        headers = {} if use_age else {"Accept": "application/vnd.npm.install-v1+json"}
        url = f"https://registry.npmjs.org/{quote(name, safe='@/')}"
        request = Request(url, headers=headers)
        # nosemgrep: python.lang.security.audit.dynamic-urllib-use-detected.dynamic-urllib-use-detected
        with urlopen(request, timeout=30) as response:
            metadata = json.load(response)
        cutoff = time.time() - min_age * 60 if use_age else None
        times = metadata.get("time", {})
        return [
            version
            for version, details in metadata.get("versions", {}).items()
            if not details.get("deprecated")
            and (
                cutoff is None
                or _release_age_excluded(name, version, excluded)
                or _released_before(times.get(version), cutoff)
            )
        ]
    if ":" in name:
        return maven_releases(name)
    # nosemgrep: python.lang.security.audit.dynamic-urllib-use-detected.dynamic-urllib-use-detected
    with urlopen(f"https://bcr.bazel.build/modules/{name}/metadata.json", timeout=30) as response:
        metadata = json.load(response)
    return [v for v in metadata["versions"] if v not in metadata.get("yanked_versions", {})]


def _fetch_text(url):
    # nosemgrep: python.lang.security.audit.dynamic-urllib-use-detected.dynamic-urllib-use-detected
    with urlopen(url, timeout=30) as response:
        return response.read().decode()


def _first(pattern, text, source):
    match = re.search(pattern, text)
    if not match:
        raise ValueError(f"No match for {pattern!r} in {source}")
    return match[1]


@cache
def bundled_error_prone(rules_java):
    """Return the Error Prone version inside the java_tools that this rules_java release uses.

    Bazel compiles Error Prone into JavaBuilder (java_tools). rules_java names the Bazel commit that
    built its java_tools (source_revision), and that commit's MODULE.bazel pins error_prone_core.
    Both files are fixed by a tag or a commit, so the answer is the same on every run.
    """
    repositories = _fetch_text(
        f"https://raw.githubusercontent.com/bazelbuild/rules_java/{rules_java}/java/repositories.bzl"
    )
    revision = _first(r'"source_revision":\s*"([0-9a-f]{40})"', repositories, "rules_java")
    pins = _fetch_text(
        f"https://raw.githubusercontent.com/bazelbuild/bazel/{revision}/MODULE.bazel"
    )
    return _first(r'"com\.google\.errorprone:error_prone_core:([0-9.]+)"', pins, "Bazel")


@cache
def contrib_error_prone(version):
    """Return the Error Prone version that a released error-prone-contrib is built on."""
    pom = _fetch_text(
        "https://repo.maven.apache.org/maven2/tech/picnic/error-prone-support/"
        f"error-prone-support/{version}/error-prone-support-{version}.pom"
    )
    return _first(r"<version\.error-prone-orig>([0-9.]+)</", pom, f"the pom of {version}")


def version_scheme(version):
    first = version.split(".")[0]
    if len(first) == 8 and first.startswith(("19", "20")):
        return "date"
    if len(first) == 4 and first.startswith(("19", "20")):
        return "year"
    return "release"


def report_skipped(skipped):
    summary = os.environ.get("GITHUB_STEP_SUMMARY")
    if summary and skipped:
        with open(summary, "a") as output:
            print("### Pins outside this update plan\n", file=output)
            coordinated = []
            for pin, reason in sorted(skipped):
                if reason == "coordinated toolchain pin":
                    coordinated.append(pin)
                else:
                    print(f"- `{pin}` — {reason}", file=output)
            if coordinated:
                print("\n<details><summary>Coordinated toolchain pins</summary>\n", file=output)
                for pin in coordinated:
                    print(f"- `{pin}`", file=output)
                print("\n</details>", file=output)


def discover():
    module = Path("MODULE.bazel").read_text()
    pins = {("bazel", bazel_name(m), m["version"]) for m in BAZEL_PINS.finditer(module)}
    tools = mise_tools()
    skipped = [
        (f"{n}@{v}", "coordinated toolchain pin")
        for n, v in tools.items()
        if n in COORDINATED_TOOLS
    ]
    bazel_version = Path(".bazelversion")
    if bazel_version.is_file():
        skipped.append(
            (f"Bazel {bazel_version.read_text().strip()}", "Bazel runtime is maintained separately")
        )
    pins.update(("mise", n, v) for n, v in tools.items() if n not in COORDINATED_TOOLS)
    pins.update(("npm", n, v) for n, v in npm_packages().items())
    for path in action_files():
        pins.update(
            ("action", m["repo"], m["version"]) for m in ACTION_PIN.finditer(path.read_text())
        )
    skips = load_skips()
    node_pin = tools.get("node", "")
    node_major = numbers(node_pin)[0] if RELEASE.fullmatch(node_pin) else None
    minor = []
    majors = {}
    banned_seen = {}
    for ecosystem, name, current in sorted(pins):
        if not RELEASE.fullmatch(current):
            skipped.append((f"{name}@{current}", "unsupported version format"))
            continue
        same, higher, held = [], [], []
        for v in releases(ecosystem, name):
            if ecosystem == "mise":
                v = v.removeprefix("v")
            if not RELEASE.fullmatch(v) or numbers(v) <= numbers(current):
                continue
            # @types/node tracks Node's major in mise.toml: behind catches up, never above.
            if (
                ecosystem == "npm"
                and name == "@types/node"
                and node_major is not None
                and numbers(v)[0] != node_major
            ):
                continue
            if banned := skip_for(skips, name, v):
                banned_seen.setdefault(id(banned), []).append(v)
                continue
            if name == CONTRIB:
                # Error Prone in rules_java's JavaBuilder is older than contrib's: it fails to load.
                rules_java = next(
                    m["version"] for m in BAZEL_PINS.finditer(module) if m["module"] == "rules_java"
                )
                bundled = bundled_error_prone(rules_java)
                built_on = contrib_error_prone(v)
                if numbers(built_on) > numbers(bundled):
                    held.append((v, f"built on Error Prone {built_on}, rules_java has {bundled}"))
                    continue
            if version_scheme(v) != version_scheme(current):
                skipped.append((f"{name}@{v}", f"different version scheme from {current}"))
            else:
                (same if numbers(v)[0] == numbers(current)[0] else higher).append(v)
        if held:
            newest, reason = max(held, key=lambda h: numbers(h[0]))
            skipped.append((f"{name}@{newest}", reason))
        if same:
            minor.append([ecosystem, name, current, max(same, key=numbers)])
        # PMD uses its own Saxon 12 engine (MODULE.bazel).
        if higher and not (name == "net.sf.saxon:Saxon-HE" and numbers(current)[0] == 12):
            # A dependency can have multiple distinct pins. Propose one upgrade per PR.
            majors.setdefault(
                (ecosystem, name), [ecosystem, name, current, max(higher, key=numbers)]
            )
    for entry in skips:
        pinned = [numbers(v) for _, n, v in pins if n == entry["artifact"] and RELEASE.fullmatch(v)]
        skipped.extend(skip_notes(entry, banned_seen.get(id(entry), []), pinned))
    report_skipped(skipped)
    return minor, majors, pins


def major_branch(ecosystem, name):
    slug = re.sub(r"[^a-z0-9.-]+", "-", name.lower())
    digest = hashlib.sha256(name.encode()).hexdigest()[:8]
    return f"{MAJOR_PREFIX}{ecosystem}-{slug}-{digest}"


def dependency_source(ecosystem, name):
    if ecosystem == "action":
        return "actions"
    if ecosystem == "bazel":
        return "maven" if ":" in name else "bazel"
    if ecosystem == "mise":
        if ":" in name:
            prefix = name.split(":", 1)[0]
            if prefix in {"npm", "pipx"}:
                return prefix
        return "mise"
    return ecosystem


def minor_branch(source):
    return f"{MINOR_PREFIX}{source}"


def pr_body(changes, security=None):
    if not changes:
        return "All proposed updates are already resolved on `main`."
    rows = [
        "| Source | Dependency | From | To | Update |",
        "| --- | --- | --- | --- | --- |",
    ]
    for ecosystem, name, old, new in changes:
        source = SOURCE_TITLES.get(dependency_source(ecosystem, name), ecosystem)
        level = next(
            label
            for label, before, after in zip(("Major", "Minor", "Patch"), numbers(old), numbers(new))
            if before != after
        )
        rows.append(f"| {source} | `{name}` | `{old}` | `{new}` | {level} |")
    for change in map(tuple, changes):
        if ids := (security or {}).get(change):
            ordered = sorted(ids, key=lambda i: (not i.startswith("GHSA-"), i))
            _, name, old, new = change
            rows.extend(
                ["", f"security: expected to fix {', '.join(ordered)} (`{name}` `{old}` → `{new}`)"]
            )
    if any(kind == "bazel" for kind, *_ in changes):
        rows.extend(
            [
                "",
                (
                    "Review the resolved Bazel module graph and Maven transitive version changes. "
                    "The verifier checks the Bazel lockfile format and rejects Maven checksum or "
                    "repository changes for artifacts that retain their version."
                ),
            ]
        )
    if any(kind == "npm" for kind, *_ in changes):
        rows.extend(
            [
                "",
                (
                    "Review any transitive version changes in `viewer/pnpm-lock.yaml`. The verifier "
                    "rejects registry source or integrity changes for packages that retain their "
                    "version."
                ),
            ]
        )
    return "\n".join(rows)


def matrix(minor, majors, open_branches, fixes=(), security_of=None):
    candidates = {}
    for (ecosystem, name), change in sorted(majors.items()):
        branch = major_branch(ecosystem, name)
        candidates[branch] = {
            "branch": branch,
            "title": f"Upgrade {name} from {change[2]} to {change[3]}",
            "changes": [change],
        }
    active = sorted(b for b in open_branches if b.startswith(MAJOR_PREFIX))
    # An obsolete PR still occupies a slot until its branch is reconciled and the PR closes.
    selected = [
        candidates.get(b, {"branch": b, "title": "Obsolete major update", "changes": []})
        for b in active
    ]
    new = [pr for b, pr in candidates.items() if b not in active]
    new.sort(key=lambda pr: tuple(pr["changes"][0]) not in fixes)
    selected.extend(new[: max(0, 3 - len(active))])

    by_source = {}
    for change in minor:
        src = dependency_source(change[0], change[1])
        by_source.setdefault(src, []).append(change)

    minor_candidates = {}
    for src, changes in sorted(by_source.items()):
        branch = minor_branch(src)
        title = f"Upgrade minor and patch {SOURCE_TITLES.get(src, src)} dependencies"
        minor_candidates[branch] = {
            "branch": branch,
            "title": title,
            "changes": changes,
        }

    active_minor = sorted(
        b for b in open_branches if b.startswith(MINOR_PREFIX) or b == MINOR_BRANCH
    )
    for b in active_minor:
        selected.append(
            minor_candidates.get(b, {"branch": b, "title": "Obsolete minor update", "changes": []})
        )
    for b, pr in sorted(minor_candidates.items()):
        if b not in active_minor:
            selected.append(pr)

    security = security_of([c for job in selected for c in job["changes"]]) if security_of else {}
    for job in selected:
        job["body"] = pr_body(job["changes"], security)
    return {"include": selected}


def read_scan(path):
    """Return an osv-scanner JSON scan, or an empty scan with one stderr line when it is unusable."""
    cause = "no scan given"
    if path:
        try:
            scan = json.loads(Path(path).read_text())
            if isinstance(scan, dict) and isinstance(scan.get("results", []), list):
                return scan
            cause = f"{path} is not an osv-scanner JSON scan"
        except (OSError, ValueError) as error:
            cause = f"cannot read {path}: {error}"
    print(f"{cause}: no update is marked as a security fix", file=sys.stderr)
    return {}


def plan(open_branches, scan_path=None):
    import dependency_advisories as advisories  # beside this file

    minor, majors, pins = discover()
    found = advisories.occurrences(read_scan(scan_path), os.getcwd())

    def security_of(changes):
        return advisories.security_fixes(found, changes, pins, numbers) if found else {}

    fixes = security_of([*minor, *majors.values()])
    planned = matrix(minor, majors, open_branches, fixes, security_of)
    selected = [c for job in planned["include"] for c in job["changes"]]
    fixed = sum(1 for o in found if advisories.security_fixes([o], selected, pins, numbers))
    print(
        f"{len(found)} advisories on main: {fixed} expected to be fixed by a selected update",
        file=sys.stderr,
    )
    return planned


def updated_module(source, targets):
    if not targets.keys() <= {(bazel_name(m), m["version"]) for m in BAZEL_PINS.finditer(source)}:
        raise ValueError("Stale Bazel pins")

    def replace(match):
        version = match["version"]
        return match[0][: -len(version)] + targets.get((bazel_name(match), version), version)

    return BAZEL_PINS.sub(replace, source)


def updated_mise(source, targets):
    # Retain comments and inline tool options when mise expands registry defaults in its output.
    lines = source.splitlines(keepends=True)
    in_tools = False
    pending = targets.copy()
    for index, line in enumerate(lines):
        if line.startswith("["):
            in_tools = line.strip() == "[tools]"
        if in_tools and "=" in line:
            key, value = line.split("=", 1)
            name = key.strip().strip('"')
            if name in pending:
                old, new = pending.pop(name)
                value, count = re.subn(
                    rf'^(\s*(?:\{{\s*version\s*=\s*)?"){re.escape(old)}(")',
                    rf"\g<1>{new}\2",
                    value,
                    count=1,
                )
                if not count:
                    raise ValueError(f"Stale or unsupported mise declaration for {name}")
                lines[index] = f"{key}={value}"
    if pending:
        raise ValueError(f"Missing mise tools: {sorted(pending)}")
    return "".join(lines)


def updated_package_json(source, targets):
    """Return package.json text with only the planned direct dependency pins updated."""
    # Relies on package.json using 2-space indent, multi-line objects, and ASCII keys/values.
    data = json.loads(source)
    pending = targets.copy()
    for section in ("dependencies", "devDependencies"):
        deps = data.get(section)
        if not isinstance(deps, dict):
            continue
        for name, current in deps.items():
            if name in pending:
                old, new = pending.pop(name)
                if current != old:
                    raise ValueError(f"Stale npm pin for {name}")
                deps[name] = new
    if pending:
        raise ValueError(f"Missing npm packages: {sorted(pending)}")
    return json.dumps(data, indent=2) + "\n"


def apply(changes):
    upgrade_actions(changes)
    mise = {name: (old, new) for kind, name, old, new in changes if kind == "mise"}
    if mise:
        config = Path(MISE_CONFIG)
        planned_config = updated_mise(config.read_text(), mise)
        before = mise_tools()
        expected = before.copy()
        for name, (old, new) in mise.items():
            if before[name] != old:
                raise ValueError(f"Stale mise pin for {name}")
            expected[name] = new
        subprocess.run(
            ["mise", "upgrade", "--no-global", "--bump", "--pin"]
            + [f"{name}@{new}" for name, (_, new) in mise.items()],
            check=True,
        )
        if mise_tools() != expected:
            raise ValueError("mise pins differ from the planned updates")
        config.write_text(planned_config)
        subprocess.run(["mise", "install", "--locked"], check=True)
        subprocess.run(["taplo", "fmt", MISE_CONFIG], check=True)

    npm = {name: (old, new) for kind, name, old, new in changes if kind == "npm"}
    if npm:
        manifest = Path(NPM_MANIFEST)
        manifest.write_text(updated_package_json(manifest.read_text(), npm))
        subprocess.run(
            ["pnpm", "install", "--lockfile-only"],
            cwd=NPM_DIR,
            stdin=subprocess.DEVNULL,
            check=True,
        )

    bazel = {(name, old): new for kind, name, old, new in changes if kind == "bazel"}
    if bazel:
        path = Path("MODULE.bazel")
        path.write_text(updated_module(path.read_text(), bazel))
        subprocess.run(["mise", "run", "pin"], check=True)
        subprocess.run(["bazel", "mod", "deps", "--lockfile_mode=update"], check=True)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("operation", choices=["plan", "apply"])
    parser.add_argument(
        "input_json", help="Open PR branch names for plan, or selected changes for apply"
    )
    parser.add_argument("--scan", help="osv-scanner JSON scan of this checkout, for plan")
    args = parser.parse_args()
    data = json.loads(args.input_json)
    if args.operation == "plan":
        print(json.dumps(plan(set(data), args.scan)))
    else:
        apply(data)
