#!/usr/bin/env bats
# SPDX-License-Identifier: MIT

load test_helper

setup() {
	export GITHUB_REPOSITORY=example/repo
	export GITHUB_OUTPUT="$BATS_TEST_TMPDIR/output"
	cd "$project"
}

@test "passes open branches to the planner and publishes the matrix" {
	stub gh 'cat <<JSON
[[{"base":{"repo":{"full_name":"example/repo"}},"head":{"repo":{"full_name":"fork/repo"},"ref":"fork"}}],
 [{"base":{"repo":{"full_name":"example/repo"}},"head":{"repo":{"full_name":"example/repo"},"ref":"automation/example"}}]]
JSON'
	stub python3 'echo "{\"include\":[]}"'
	run bash tools/build/plan-dependency-prs.bash
	[ "$status" -eq 0 ]
	[ "$(cat "$GITHUB_OUTPUT")" = 'matrix={"include":[]}' ]
	[ "$(cat "$BATS_TEST_TMPDIR/python3.args")" = $'tools/build/upgrade_dependencies.py\nplan\n["automation/example"]' ]
}

# A checkout with the two Maven locks, one artifact each, for the scan of the plan step.
scan_tree() {
	local tree="$BATS_TEST_TMPDIR/tree"
	mkdir -p "$tree/tools/build" "$tree/tools/tasks/lint"
	cp "$project/tools/tasks/lint/maven-sbom.jq" "$tree/tools/tasks/lint/"
	for lock in maven_install pmd_maven_install; do
		echo '{"artifacts":{"org.example:lib":{"version":"1.0.0"}}}' >"$tree/tools/build/$lock.json"
	done
	cd "$tree"
	stub gh 'echo "[]"'
	stub python3 'echo "{\"include\":[]}"'
}

@test "scans the checkout with the Maven locks as SBOMs and gives the scan to the planner" {
	scan_tree
	stub osv-scanner 'echo "{\"results\":[]}"; exit 1'
	run bash "$project/tools/build/plan-dependency-prs.bash"
	[ "$status" -eq 0 ]
	[ "$(cat "$GITHUB_OUTPUT")" = 'matrix={"include":[]}' ]
	[ "$(args_of osv-scanner)" = $'scan\nsource\n--format\njson\n--config\ntools/build/osv-scanner.toml\n--no-resolve\n--recursive\n.' ]
	[ "$(jq -r '.components[0].purl' tools/build/pmd_maven_install.cdx.json)" = pkg:maven/org.example/lib@1.0.0 ]
	[ -s tools/build/maven_install.cdx.json ]
	[ "$(sed -n 4p "$BATS_TEST_TMPDIR/python3.args")" = --scan ]
}

@test "a failed scan leaves no update marked, and the updates go on" {
	scan_tree
	stub osv-scanner 'echo "no packages" >&2; exit 127'
	run bash "$project/tools/build/plan-dependency-prs.bash"
	[ "$status" -eq 0 ]
	[ "$(cat "$GITHUB_OUTPUT")" = 'matrix={"include":[]}' ]
	[ "$(cat "$BATS_TEST_TMPDIR/python3.args")" = $'tools/build/upgrade_dependencies.py\nplan\n[]' ]
	[[ "$output" == *"The scan of the checkout failed (exit 127): no update is marked as a security fix"* ]] || false
}

@test "a GitHub inventory failure cannot allocate new PR slots" {
	stub gh 'exit 1'
	stub python3 'exit 0'
	run bash tools/build/plan-dependency-prs.bash
	[ "$status" -ne 0 ]
	[ ! -e "$BATS_TEST_TMPDIR/python3.args" ]
	[ ! -s "$GITHUB_OUTPUT" ]
}

@test "a failed planner cannot publish a partial matrix" {
	stub gh 'echo "[]"'
	stub python3 'echo partial; exit 1'
	run bash tools/build/plan-dependency-prs.bash
	[ "$status" -ne 0 ]
	[ ! -s "$GITHUB_OUTPUT" ]
}

@test "each major PR has one upgrade and minor and patch PRs are separated by source" {
	PLANNER="$project/tools/build/upgrade_dependencies.py" python3 -B - <<'PY'
import os
import runpy
from pathlib import Path
from unittest.mock import patch

planner = runpy.run_path(os.environ["PLANNER"])
os.chdir(os.environ["BATS_TEST_TMPDIR"])
# The same library appears with different pins in two Maven installations.
Path("MODULE.bazel").write_text('    "org:lib:1.0.0",\n    "org:lib:2.0.0",\n')
with patch.dict(planner["discover"].__globals__, {
    "mise_tools": lambda: {"a": "1.0", "b": "1.0", "c": "1.0", "d": "1.0"},
    "releases": lambda *_: ["1.0.1", "2.1", "3.0"],
}):
    minor, majors, _ = planner["discover"]()
existing = planner["major_branch"]("mise", "d")
jobs = planner["matrix"](minor, majors, {existing})["include"]
major_jobs = [job for job in jobs if not job["branch"].startswith(planner["MINOR_PREFIX"])]
assert len(major_jobs) == 3
obsolete = planner["major_branch"]("mise", "retired")
active = {existing, obsolete}
refreshed = planner["matrix"](minor, majors, active)["include"]
assert len(refreshed) == 5
assert next(j for j in refreshed if j["branch"] == obsolete)["changes"] == []
assert any(j["branch"] == existing for j in refreshed)
# Once the major merges, its old same-major patch is no longer in the refreshed minor PR.
with patch.dict(planner["discover"].__globals__, {
    "mise_tools": lambda: {"a": "1.0", "b": "1.0", "c": "1.0", "d": "3.0"},
    "releases": lambda *_: ["1.0.1", "2.1", "3.0"],
}):
    after_merge = planner["matrix"](*planner["discover"]()[:2], set())["include"]
assert all(c[1] != "d" for j in after_merge for c in j["changes"])
assert existing in [job["branch"] for job in major_jobs]
for job in major_jobs:
    change, = job["changes"]
    assert change[2].split(".")[0] != change[3].split(".")[0]
    assert len(job["body"].split("\n\n")[0].splitlines()) == 3
    assert f"| `{change[1]}` | `{change[2]}` | `{change[3]}` | Major |" in job["body"]
assert len({job["changes"][0][1] for job in major_jobs}) == 3

minor_jobs = [job for job in jobs if job["branch"].startswith(planner["MINOR_PREFIX"])]
assert len(minor_jobs) == 2
maven_job, = [j for j in minor_jobs if j["branch"] == planner["minor_branch"]("maven")]
assert len(maven_job["changes"]) == 2
assert "| Maven | `org:lib` | `2.0.0` | `2.1` | Minor |" in maven_job["body"]
mise_job, = [j for j in minor_jobs if j["branch"] == planner["minor_branch"]("mise")]
assert len(mise_job["changes"]) == 4
assert "| mise | `a` | `1.0` | `1.0.1` | Patch |" in mise_job["body"]
PY
}

@test "action releases join the shared PR plan and pinact updates matching workflow and composite uses" {
	PLANNER="$project/tools/build/upgrade_dependencies.py" python3 -B - <<'PY'
import os
import runpy
import subprocess
from pathlib import Path
from unittest.mock import patch

planner = runpy.run_path(os.environ["PLANNER"])
os.chdir(os.environ["BATS_TEST_TMPDIR"])
Path("MODULE.bazel").touch()
workflow = Path(".github/workflows/ci.yml")
composite = Path(".github/actions/setup/action.yaml")
old_sha, new_sha = "a"*40, "b"*40
for path in (workflow, composite):
    path.parent.mkdir(parents=True)
    path.write_text(f"  - uses: owner/project/sub@{old_sha} # v1.0.0\n  - uses: ./local\n")
subprocess.run(["git", "init", "-q"], check=True)
subprocess.run(["git", "add", ".github"], check=True)
def pinact(args, **kwargs):
    assert args[-2:] == [composite, workflow]
    if "--diff-file" in args:
        assert kwargs["input"].count(b"+  - uses: owner/project/sub@v1.2.0") == 2
        for path in args[-2:]:
            path.write_text(path.read_text().replace("@v1.2.0", f"@{new_sha} # v1.2.0"))
    else:
        assert args[:4] == ["pinact", "run", "--fix=false", "--no-api"]

# Keep the real git diff and stub only the two pinact calls.
real_run = subprocess.run
def run(args, **kwargs):
    return pinact(args, **kwargs) if args[0] == "pinact" else real_run(args, **kwargs)
with patch.dict(planner["discover"].__globals__, {
    "mise_tools": lambda: {},
    "action_tags": lambda repo: {"1.2.0":"v1.2.0", "2.0.0":"v2.0.0"},
}), patch.object(subprocess, "run", side_effect=run):
    minor, majors, _ = planner["discover"]()
    assert minor == [["action", "owner/project", "1.0.0", "1.2.0"]]
    assert list(majors.values()) == [["action", "owner/project", "1.0.0", "2.0.0"]]
    planner["apply"](minor)
for path in (workflow, composite):
    assert path.read_text() == f"  - uses: owner/project/sub@{new_sha} # v1.2.0\n  - uses: ./local\n"
PY
}

@test "error-prone-contrib is offered only up to the Error Prone that rules_java bundles" {
	PLANNER="$project/tools/build/upgrade_dependencies.py" python3 -B - <<'PY'
import os
import runpy
from pathlib import Path
from unittest.mock import patch

planner = runpy.run_path(os.environ["PLANNER"])
os.chdir(os.environ["BATS_TEST_TMPDIR"])
contrib = planner["CONTRIB"]
Path("MODULE.bazel").write_text(
    'bazel_dep(name = "rules_java", version = "9.9.0")\n    "%s:0.30.0",\n' % contrib
)
summary = Path("summary.md")
os.environ["GITHUB_STEP_SUMMARY"] = str(summary)
built_on = {"0.30.0": "2.50.0", "0.30.1": "2.50.0", "0.31.0": "2.53.0"}

def plan(bundled):
    summary.write_text("")
    with patch.dict(planner["discover"].__globals__, {
        "mise_tools": lambda: {},
        "releases": lambda *_: list(built_on),
        "bundled_error_prone": lambda rules_java: bundled if rules_java == "9.9.0" else None,
        "contrib_error_prone": built_on.__getitem__,
    }):
        return planner["discover"]()

# Newer Error Prone than the bundled one: the newest release that fits is offered, the rest is held.
minor, majors, _ = plan("2.50.0")
assert minor == [["bazel", contrib, "0.30.0", "0.30.1"]] and not majors
assert f"- `{contrib}@0.31.0` — built on Error Prone 2.53.0, rules_java has 2.50.0" in summary.read_text()
# Equal or older Error Prone: the release is offered and nothing is held.
minor, *_ = plan("2.53.0")
assert minor == [["bazel", contrib, "0.30.0", "0.31.0"]]
assert "Error Prone" not in summary.read_text()
PY
}

@test "reports uncovered pins and separates calendar releases from numeric Maven versions" {
	PLANNER="$project/tools/build/upgrade_dependencies.py" python3 -B - <<'PY'
import os
import runpy
from pathlib import Path
from unittest.mock import patch

p = runpy.run_path(os.environ["PLANNER"])
os.chdir(os.environ["BATS_TEST_TMPDIR"])
Path(".bazelversion").write_text("9.3.1")
Path("MODULE.bazel").write_text('    "g:ordinary:2.1",\n    "g:bom:2025.0.2",\n    "g:builder:53",\n    "g:zstd:1.5.7-4",\n')
os.environ["GITHUB_STEP_SUMMARY"] = "summary"
versions = {"g:ordinary": ["2.2", "20030203"], "g:bom": ["2026.0.1"], "g:builder": ["54"], "tool": ["v1.0.1"]}
with patch.dict(p["discover"].__globals__, {
    "mise_tools": lambda: {"node":"24.0.0", "tool":"1.0.0"},
    "releases": lambda kind, name: versions[name],
}):
    minor, majors, _ = p["discover"]()
assert [c[-1] for c in minor] == ["2.2", "1.0.1"]
assert sorted(c[-1] for c in majors.values()) == ["2026.0.1", "54"]
summary = Path("summary").read_text()
assert all(s in summary for s in ["20030203", "Bazel 9.3.1", "node@24.0.0", "g:zstd@1.5.7-4"])
PY
}

@test "publisher verifies the planned action SHA and rejects extra workflow edits or files" {
	make_repo
	cd "$repo"
	VERIFY="$project/tools/build" python3 -B - <<'PY'
import os, sys, subprocess
from pathlib import Path
from unittest.mock import patch

sys.path.insert(0, os.environ["VERIFY"])
import verify_dependency_patch as publisher
def git(*args):
    return subprocess.check_output(["git", *args])
path = Path(".github/workflows/test.yml")
path.parent.mkdir(parents=True)
old = "  - uses: owner/action@" + "a"*40 + " # v1.0.0\n"
new = old.replace("a"*40, "b"*40).replace("1.0.0", "1.1.0")
path.write_text(old)
git("add", ".")
git("commit", "-qm", "fixture")
changes = [["action","owner/action","1.0.0","1.1.0"]]
artifact = Path(os.environ["BATS_TEST_TMPDIR"]) / "artifact.patch"
for contents, extra, valid in [(new, False, True), (new + "  - run: echo extra\n", False, False),
                               (new.replace("b"*40,"c"*40), False, False), (new, True, False)]:
    path.write_text(contents)
    if extra:
        Path("extra").write_text("unplanned")
    git("add", "-A")
    artifact.write_bytes(git("diff", "--cached", "--binary"))
    git("reset", "--hard", "-q", "HEAD")
    with patch.object(publisher, "release_pin", return_value="b"*40 + " # v1.1.0"):
        try:
            workflows_changed = publisher.verify_patch(artifact, changes)
        except ValueError:
            assert not valid
            assert path.read_text() == old
        else:
            assert valid and workflows_changed and path.read_text() == new
    git("reset", "--hard", "-q", "HEAD")
artifact.write_bytes(b"")
assert not publisher.verify_patch(artifact, [])
assert not git("diff","--cached")
PY
}

@test "mise locks can change only the planned tool version; other pins retain their URLs and checksums" {
	VERIFY="$project/tools/build" python3 -B - <<'PY'
import os, sys
from copy import deepcopy
sys.path.insert(0, os.environ["VERIFY"])
from verify_dependency_patch import verify_mise_lock

def entry(version):
    return {"version": version, "backend": "github:example/tool", "specifiers": [version],
            "platforms.linux-x64": {"url": "https://example.com/tool", "checksum": "original"}}

before = {"lockfile_version": 4, "tools": {"tool": [entry("1.0")], "other": [entry("3.0")]}}
good = deepcopy(before)
good["tools"]["tool"] = [entry("1.1")]
planned = {"tool": ("1.0", "1.1")}
verify_mise_lock(before, good, planned)
for mutate in (
    lambda lock: lock["tools"]["other"][0]["platforms.linux-x64"].update(url="https://elsewhere.invalid/tool"),
    lambda lock: lock["tools"]["other"][0]["platforms.linux-x64"].update(checksum="replaced"),
    lambda lock: lock["tools"]["tool"][0].update(version="2.0"),
    lambda lock: lock["tools"].pop("other"),
    lambda lock: lock.update(lockfile_version=5),
):
    bad = deepcopy(good)
    mutate(bad)
    try:
        verify_mise_lock(before, bad, planned)
    except ValueError:
        continue
    raise AssertionError("unplanned mise lock edit passed verification")
PY
}

@test "Maven repins may upgrade transitives but cannot replace the bytes or source of an unchanged version" {
	VERIFY="$project/tools/build" python3 -B - <<'PY'
import os, sys
from copy import deepcopy
sys.path.insert(0, os.environ["VERIFY"])
from verify_dependency_patch import verify_maven_lock

artifact = {"version": "1.0", "shasums": {"jar": "old"}}
before = {"version": "2", "artifacts": {"g:a": artifact}, "repositories": {
    "https://one/": ["g:a","g:a:jar:data"], "https://two/": []}}
good = deepcopy(before)
good["artifacts"]["g:a"] = {"version": "1.1", "shasums": {"jar": "new"}}
verify_maven_lock(before, good)
for mutate in (
    lambda l: l["artifacts"]["g:a"]["shasums"].update(jar="changed"),
    lambda l: l["repositories"]["https://two/"].append("g:a:jar:data"),
    lambda l: l["repositories"].update({"https://unplanned/": ["g:a"]}),
):
    bad = deepcopy(before)
    mutate(bad)
    try:
        verify_maven_lock(before, bad)
    except ValueError:
        continue
    raise AssertionError("Maven artifact replacement passed verification")
PY
}

@test "npm packages join the shared PR plan, @types/node tracks Node major, and apply installs lockfile" {
	PLANNER="$project/tools/build/upgrade_dependencies.py" python3 -B - <<'PY'
import json
import os
import runpy
import subprocess
from pathlib import Path
from unittest.mock import patch

planner = runpy.run_path(os.environ["PLANNER"])
os.chdir(os.environ["BATS_TEST_TMPDIR"])
Path("MODULE.bazel").touch()
manifest = Path("viewer/package.json")
manifest.parent.mkdir()
manifest.write_text(
    json.dumps(
        {
            "private": True,
            "devDependencies": {
                "@types/node": "24.19.4",
                "stylelint": "18.1.0",
                "vitest": "5.1.0",
            },
        },
        indent=2,
    )
    + "\n"
)
npm_versions = {
    "@types/node": ["22.10.1", "24.19.5", "24.19.6-beta.0", "26.0.0"],
    "stylelint": ["18.2.0", "19.0.0"],
    "vitest": ["5.1.2"],
}
pnpm_calls = []
def fake_run(args, **kwargs):
    pnpm_calls.append((args, kwargs.get("stdin"), kwargs.get("cwd")))

with patch.dict(planner["discover"].__globals__, {
    "mise_tools": lambda: {"node": "24.22.1"},
    "releases": lambda kind, name: npm_versions[name],
}), patch.object(subprocess, "run", side_effect=fake_run):
    minor, majors, _ = planner["discover"]()
    jobs = planner["matrix"](minor, majors, set())["include"]
    npm_minor, = [j for j in jobs if j["branch"] == planner["minor_branch"]("npm")]
    assert npm_minor["changes"] == [
        ["npm", "@types/node", "24.19.4", "24.19.5"],
        ["npm", "stylelint", "18.1.0", "18.2.0"],
        ["npm", "vitest", "5.1.0", "5.1.2"],
    ]
    assert "| npm | `stylelint` | `18.1.0` | `18.2.0` | Minor |" in npm_minor["body"]
    assert list(majors.values()) == [["npm", "stylelint", "18.1.0", "19.0.0"]]
    planner["apply"](npm_minor["changes"])

    # When @types/node is behind Node's major, it proposes catching up to 24.x rather than 26.0.0.
    manifest.write_text(
        json.dumps({"private": True, "devDependencies": {"@types/node": "22.10.0"}}, indent=2) + "\n"
    )
    behind_minor, behind_majors, _ = planner["discover"]()
    assert behind_minor == []
    assert list(behind_majors.values()) == [["npm", "@types/node", "22.10.0", "24.19.5"]]

updated = json.loads(manifest.read_text())
assert updated["devDependencies"] == {"@types/node": "22.10.0"}
assert pnpm_calls == [(["pnpm", "install", "--lockfile-only"], subprocess.DEVNULL, "viewer")]
PY
}

@test "npm registry discovery skips deprecated releases and enforces pnpm minimumReleaseAge" {
	PLANNER="$project/tools/build/upgrade_dependencies.py" python3 -B - <<'PY'
from datetime import datetime, timedelta, timezone
import io
import json
import os
import runpy
import subprocess
from unittest.mock import patch

planner = runpy.run_path(os.environ["PLANNER"])
os.chdir(os.environ["BATS_TEST_TMPDIR"])
now = datetime.now(timezone.utc)
old_ts = (now - timedelta(days=5)).isoformat().replace("+00:00", "Z")
fresh_ts = (now - timedelta(hours=6)).isoformat().replace("+00:00", "Z")
config_calls = []
headers_seen = {}

def fake_config(args, **kwargs):
    assert args[:3] == ["pnpm", "config", "get"] and args[4:] == ["--json"]
    assert kwargs["cwd"] == "viewer"
    config_calls.append(args[3])
    return "4320\n" if args[3] == "minimumReleaseAge" else '["@types/*", "pinned-pkg@1.2.0"]\n'

def fake_urlopen(request, timeout=30):
    name = request.full_url.removeprefix("https://registry.npmjs.org/")
    headers_seen[name] = dict(request.header_items())
    payload = {
        "versions": {
            "1.0.0": {},
            "1.0.1": {"deprecated": "broken"},
            "1.1.0": {},
            "1.2.0": {},
            "1.3.0": {},
        },
        "time": {
            "1.0.0": old_ts,
            "1.0.1": old_ts,
            "1.1.0": old_ts,
            "1.2.0": fresh_ts,
            "1.3.0": fresh_ts,
        },
    }
    return io.BytesIO(json.dumps(payload).encode())

with patch.dict(planner["discover"].__globals__, {"urlopen": fake_urlopen}), patch.object(
    subprocess, "check_output", side_effect=fake_config
):
    assert planner["releases"]("npm", "stylelint") == ["1.0.0", "1.1.0"]
    assert planner["releases"]("npm", "@types/node") == ["1.0.0", "1.1.0", "1.2.0", "1.3.0"]
    assert planner["releases"]("npm", "pinned-pkg") == ["1.0.0", "1.1.0", "1.2.0"]

assert config_calls == ["minimumReleaseAge", "minimumReleaseAgeExclude"]
assert "Accept" not in headers_seen["stylelint"]
assert "Accept" not in headers_seen["pinned-pkg"]
assert headers_seen["@types/node"]["Accept"] == "application/vnd.npm.install-v1+json"
PY
}

@test "pnpm locks may upgrade transitives but cannot spoof package.json, integrity, or tarball URLs" {
	make_repo
	cd "$repo"
	VERIFY="$project/tools/build" python3 -B - <<'PY'
import json, os, subprocess, sys
from pathlib import Path

sys.path.insert(0, os.environ["VERIFY"])
import verify_dependency_patch as publisher

def git(*args):
    return subprocess.check_output(["git", *args])

manifest = Path("viewer/package.json")
manifest.parent.mkdir()
manifest.write_text(json.dumps({"private": True, "devDependencies": {"stylelint": "18.1.0"}}, indent=2) + "\n")
lock = Path("viewer/pnpm-lock.yaml")
before_lock = "\n".join([
    "lockfileVersion: '9.0'",
    "",
    "settings:",
    "  autoInstallPeers: true",
    "",
    "importers:",
    "  .:",
    "    devDependencies:",
    "      stylelint:",
    "        specifier: 18.1.0",
    "        version: 18.1.0",
    "",
    "packages:",
    "  entities@7.0.1:",
    "    resolution: {integrity: sha512-EEEEEEEEEEEEEEEEEEEEEEEEEEEEEEEEEEEEEEEEEEEEEEEEEEEEEEEEEEEEEEEEEEEEEEEEEEEEEEEEEEEEEE==}",
    "  stylelint@18.1.0:",
    "    resolution: {integrity: sha512-AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA==}",
    "  ws@8.22.1:",
    "    resolution: {integrity: sha512-BBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBB==}",
    "",
    "snapshots:",
    "  entities@7.0.1: {}",
    "  stylelint@18.1.0: {}",
    "  ws@8.22.1: {}",
    "",
])
lock.write_text(before_lock)
git("add", ".")
git("commit", "-qm", "fixture")

changes = [["npm", "stylelint", "18.1.0", "18.2.0"]]
good_manifest = json.dumps({"private": True, "devDependencies": {"stylelint": "18.2.0"}}, indent=2) + "\n"
good_lock = (
    before_lock
    .replace("specifier: 18.1.0", "specifier: 18.2.0")
    .replace("version: 18.1.0", "version: 18.2.0")
    .replace("stylelint@18.1.0", "stylelint@18.2.0")
    .replace("ws@8.22.1", "ws@8.23.1")
)
manifest.write_text(good_manifest)
lock.write_text(good_lock)
git("add", "-A")
artifact = Path(os.environ["BATS_TEST_TMPDIR"]) / "npm.patch"
artifact.write_bytes(git("diff", "--cached", "--binary"))
git("reset", "--hard", "-q", "HEAD")
assert not publisher.verify_patch(artifact, changes)
assert json.loads(manifest.read_text())["devDependencies"]["stylelint"] == "18.2.0"
git("reset", "--hard", "-q", "HEAD")

bad_cases = [
    (
        json.dumps({"private": True, "scripts": {"postinstall": "evil"}, "devDependencies": {"stylelint": "18.2.0"}}, indent=2) + "\n",
        good_lock,
        "Unexpected changes in viewer/package.json",
    ),
    (
        good_manifest,
        good_lock.replace("sha512-EEEE", "sha512-FFFF"),
        "Immutable npm package changed: entities@7.0.1",
    ),
    (
        good_manifest,
        good_lock + "overrides:\n  ws: 1.0.0\n",
        "Unexpected top-level pnpm lock section",
    ),
    (
        good_manifest,
        good_lock.replace("resolution: {integrity: sha512-AAAA", "resolution: {tarball: https://evil.invalid/a.tgz, integrity: sha512-AAAA"),
        "Unexpected pnpm package resolution",
    ),
    (
        good_manifest,
        before_lock,
        "Patch omits the planned pnpm lock update",
    ),
]
for bad_manifest, bad_lock, expected_error in bad_cases:
    manifest.write_text(bad_manifest)
    lock.write_text(bad_lock)
    git("add", "-A")
    artifact.write_bytes(git("diff", "--cached", "--binary"))
    git("reset", "--hard", "-q", "HEAD")
    try:
        publisher.verify_patch(artifact, changes)
    except ValueError as exc:
        assert expected_error in str(exc), f"Expected {expected_error!r}, got {str(exc)!r}"
    else:
        raise AssertionError("Tampered npm patch passed verification")
PY
}

@test "verifier accepts pmd_maven_install.json updates and rejects checksum tampering" {
	VERIFY="$project/tools/build" python3 -B - <<'PY'
import json, os, subprocess, sys
from pathlib import Path

sys.path.insert(0, os.environ["VERIFY"])
import verify_dependency_patch as publisher

def git(*args):
    return subprocess.check_output(["git", *args])

repo = Path(os.environ["BATS_TEST_TMPDIR"]) / "repo"
repo.mkdir()
os.chdir(repo)
git("init", "-q", "-b", "main")
git("config", "user.email", "tests@example.invalid")
git("config", "user.name", "Task tests")

module = repo / "MODULE.bazel"
module.write_text('    "org.slf4j:slf4j-simple:2.0.17",\n')
pmd_lock = repo / "tools/build/pmd_maven_install.json"
pmd_lock.parent.mkdir(parents=True)
before_lock = {
    "version": "3",
    "artifacts": {
        "net.sf.saxon:Saxon-HE": {"version": "12.10", "shasums": {"jar": "old-saxon"}},
        "org.slf4j:slf4j-simple": {"version": "2.0.17", "shasums": {"jar": "old-slf4j"}},
    },
    "repositories": {"https://repo1.maven.org/maven2/": ["net.sf.saxon:Saxon-HE", "org.slf4j:slf4j-simple"]},
}
pmd_lock.write_text(json.dumps(before_lock, indent=2) + "\n")
git("add", ".")
git("commit", "-qm", "fixture")

changes = [["bazel", "org.slf4j:slf4j-simple", "2.0.17", "2.0.20"]]
good_lock = json.loads(json.dumps(before_lock))
good_lock["artifacts"]["org.slf4j:slf4j-simple"] = {"version": "2.0.20", "shasums": {"jar": "new-slf4j"}}
module.write_text('    "org.slf4j:slf4j-simple:2.0.20",\n')
pmd_lock.write_text(json.dumps(good_lock, indent=2) + "\n")
git("add", "-A")
patch = Path(os.environ["BATS_TEST_TMPDIR"]) / "pmd.patch"
patch.write_bytes(git("diff", "--cached", "--binary"))
git("reset", "--hard", "-q", "HEAD")
assert not publisher.verify_patch(patch, changes)
git("reset", "--hard", "-q", "HEAD")

bad_lock = json.loads(json.dumps(good_lock))
bad_lock["artifacts"]["net.sf.saxon:Saxon-HE"]["shasums"]["jar"] = "tampered"
module.write_text('    "org.slf4j:slf4j-simple:2.0.20",\n')
pmd_lock.write_text(json.dumps(bad_lock, indent=2) + "\n")
git("add", "-A")
patch.write_bytes(git("diff", "--cached", "--binary"))
git("reset", "--hard", "-q", "HEAD")
try:
    publisher.verify_patch(patch, changes)
except ValueError as exc:
    assert "Immutable Maven artifact changed: net.sf.saxon:Saxon-HE:12.10" in str(exc)
else:
    raise AssertionError("Tampered pmd_maven_install.json passed verification")
PY
}

@test "verifier rejects any change to the multitool lock" {
	VERIFY="$project/tools/build" python3 -B - <<'PY'
import os, subprocess, sys
from pathlib import Path

sys.path.insert(0, os.environ["VERIFY"])
import verify_dependency_patch as publisher

def git(*args):
    return subprocess.check_output(["git", *args])

repo = Path(os.environ["BATS_TEST_TMPDIR"]) / "repo"
repo.mkdir()
os.chdir(repo)
git("init", "-q", "-b", "main")
git("config", "user.email", "tests@example.invalid")
git("config", "user.name", "Task tests")
lock = repo / "tools/build/multitool.lock.json"
lock.parent.mkdir(parents=True)
lock.write_text('{"tbls": {"sha256": "old"}}\n')
git("add", ".")
git("commit", "-qm", "fixture")
lock.write_text('{"tbls": {"sha256": "tampered"}}\n')
git("add", "-A")
patch = Path(os.environ["BATS_TEST_TMPDIR"]) / "multitool.patch"
patch.write_bytes(git("diff", "--cached", "--binary"))
git("reset", "--hard", "-q", "HEAD")
try:
    publisher.verify_patch(patch, [])
except ValueError as exc:
    assert "Unplanned change to tools/build/multitool.lock.json" in str(exc), str(exc)
else:
    raise AssertionError("Patch that changes the multitool lock passed verification")
PY
}
