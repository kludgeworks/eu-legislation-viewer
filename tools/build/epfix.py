# SPDX-License-Identifier: MIT
"""Apply one Error Prone check's fix in place, with javac and Error Prone as a javac plugin.

usage: python3 -I tools/build/epfix.py CHECK FINDINGS AQUERY_JSON   (from the repository root)
Bazel's JavaBuilder ignores -XepPatchChecks, so this runs javac again, outside Bazel, for each Javac
action of AQUERY_JSON (bazel aquery --output=jsonproto) whose sources hold a finding of CHECK in
FINDINGS (lines "CHECK path:line"). The build must have made the action's jars first.
"""

import json
import os
import shutil
import subprocess
import sys
import tempfile

check, findings, aquery = sys.argv[1:4]
ob = subprocess.run(["bazel", "info", "output_base"], capture_output=True, text=True, check=True)
OB = ob.stdout.strip()
EXEC = OB + "/execroot/_main"
JB = OB + "/external/rules_java++toolchains+remote_java_tools/java_tools/JavaBuilder_deploy.jar"
with open(findings) as lines:
    files = {w[1].rsplit(":", 1)[0] for w in map(str.split, lines) if w and w[0] == check}
with open(aquery) as f:
    AQ = json.load(f)
frag = {f["id"]: f for f in AQ["pathFragments"]}
dsets = {d["id"]: d for d in AQ["depSetOfFiles"]}


def fpath(i):
    parts = []
    while i:
        parts.append(frag[i]["label"])
        i = frag[i].get("parentId")
    return "/".join(reversed(parts))


art = {a["id"]: fpath(a["pathFragmentId"]) for a in AQ["artifacts"]}


def inputs(ids, seen):
    out = []
    for i in ids:
        if i not in seen:
            seen.add(i)
            out += [art[a] for a in dsets[i].get("directArtifactIds", [])]
            out += inputs(dsets[i].get("transitiveDepSetIds", []), seen)
    return out


def parse(args):
    flags, cur = {"jvm": []}, None
    for a in args[1:]:
        if a.startswith("--add-"):
            flags["jvm"].append(a)
        elif cur == "--javacopts" and a == "--":
            cur = None
        elif cur != "--javacopts" and a.startswith("--") and not a.startswith("--should-stop"):
            cur = a
            flags.setdefault(cur, [])
        elif cur:
            flags[cur].append(a)
    return flags


def real(jar):
    for alt in (
        jar,
        jar.replace("-hjar.jar", ".jar"),
        jar.replace("/header_", "/processed_"),
        jar.replace("/header_", "/"),
    ):
        if os.path.exists(os.path.join(EXEC, alt)):
            return alt
    print("    missing jar:", jar)
    return jar


chosen = {}
for act in AQ["actions"]:
    f = parse(act["arguments"])
    out = f.get("--output", [""])[0]
    if "-exec" not in out and files & set(f.get("--sources", [])) and out not in chosen:
        skip = set(f.get("--processorpath", []))
        jars = inputs(act.get("inputDepSetIds", []), set())
        f["cp"] = [
            p
            for p in jars
            if p.endswith(".jar")
            and p not in skip
            and "remote_java_tools" not in p
            and "remotejdk" not in p
        ]
        chosen[out] = (f, act["arguments"][0])
covered = set().union(*(set(f["--sources"]) for f, _ in chosen.values())) & files
print(
    f"{check}: {len(files)} files with findings, {len(chosen)} compile actions, uncovered: {sorted(files - covered)}"
)
rc_all = 0
for out, (f, java) in chosen.items():
    opts, jo, i = [], f["--javacopts"], 0
    while i < len(jo):
        if jo[i] in ("-source", "-target"):
            opts += jo[i : i + 2]
            i += 1
        elif jo[i] in ("-parameters", "-g") or jo[i].startswith(("-A", "-XD", "--should-stop")):
            opts.append(jo[i])
        i += 1
    procpath = [p for p in f.get("--processorpath", []) if "nullaway" not in p]
    tmp = tempfile.mkdtemp()
    cmd = [
        os.path.join(EXEC, java),
        *f["jvm"],
        "--add-modules=ALL-SYSTEM",
        "-m",
        "jdk.compiler/com.sun.tools.javac.Main",
    ]
    cmd += ["-d", tmp, "-s", tmp, "-implicit:none", "-nowarn", "-Xmaxwarns", "1000", *opts]
    cmd += ["-cp", ":".join(map(real, f["cp"])), "-processorpath", ":".join([JB, *procpath])]
    if f.get("--processors"):
        cmd += ["-processor", ",".join(f["--processors"])]
    elif not procpath:
        cmd += ["-proc:none"]
    cmd += [
        f"-Xplugin:ErrorProne -XepDisableAllChecks -Xep:{check}:WARN -XepPatchChecks:{check} -XepPatchLocation:IN_PLACE"
    ]
    r = subprocess.run(cmd + f["--sources"], check=False, cwd=EXEC, capture_output=True, text=True)
    errs = [e for e in r.stderr.splitlines() if ": error:" in e or "Exception" in e][:5]
    print(
        f"  {out.split('/bin/')[-1]}: javac exit {r.returncode}"
        + "".join("\n    " + e for e in errs)
    )
    rc_all |= r.returncode
    shutil.rmtree(tmp)
sys.exit(rc_all)
