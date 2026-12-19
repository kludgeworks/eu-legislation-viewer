# SPDX-License-Identifier: MIT
"""Read Error Prone's findings from a Bazel build log; print them as text or SARIF 2.1.0.

usage: python3 -I findings.py LOG [--check NAME]... [--refaster] [--path P]... [--format text|sarif]
       [--output FILE] [--epfix FILE]
Exit status 1 when a finding is open. --epfix writes "CHECK path:line" lines for epfix.py.
"""

import argparse
import collections
import json
import re
import sys

p = argparse.ArgumentParser()
p.add_argument("log")
p.add_argument("--check", action="append", default=[])
p.add_argument("--refaster", action="store_true")
p.add_argument("--path", action="append", default=[])
p.add_argument("--format", choices=["text", "sarif"], default="text")
p.add_argument("--output")
p.add_argument("--epfix")
a = p.parse_args()
head = re.compile(r"^([^\s:]+\.java):(\d+): (?:warning|error): \[([A-Za-z0-9]+)( Rule)?\] (.*)$")
paths = [x.rstrip("/") for x in a.path]
found = {}
with open(a.log, errors="replace") as log:
    lines = log.read().splitlines()
for n, line in enumerate(lines):
    m = head.match(line)
    if not m:
        continue
    file, row, check, rule, message = m.groups()
    if rule:
        check, _, message = message.partition(": ")
    wanted = a.refaster if rule else check in a.check
    if not wanted or paths and not any(file == x or file.startswith(x + "/") for x in paths):
        continue
    caret = lines[n + 2].find("^") + 1 if n + 2 < len(lines) and lines[n + 2].strip() == "^" else 0
    found[(file, int(row), caret, check)] = message
results = sorted(found.items())
if a.epfix:
    with open(a.epfix, "w") as out:
        out.writelines(f"{c} {f}:{r}\n" for (f, r, _, c) in found)
out = open(a.output, "w") if a.output else sys.stdout  # noqa: SIM115 (closed at exit)
if a.format == "sarif":
    sarif = []
    for (file, row, col, check), message in results:
        region = {"startLine": row, **({"startColumn": col} if col else {})}
        loc = {"physicalLocation": {"artifactLocation": {"uri": file}, "region": region}}
        sarif.append(
            {"ruleId": check, "level": "warning", "message": {"text": message}, "locations": [loc]}
        )
    rules = [{"id": r} for r in sorted({c for (_, _, _, c) in found})]
    run = {"tool": {"driver": {"name": "Error Prone", "rules": rules}}, "results": sarif}
    doc = {
        "$schema": "https://json.schemastore.org/sarif-2.1.0.json",
        "version": "2.1.0",
        "runs": [run],
    }
    json.dump(doc, out, indent=2)
    out.write("\n")
else:
    for (file, row, _, check), message in results:
        print(f"{file}:{row}  {check}  {message}", file=out)
    counts = collections.Counter(c.split(".")[0] for (_, _, _, c) in found)
    for group, count in sorted(counts.items(), key=lambda kv: (-kv[1], kv[0])):
        print(f"{count:6}  {group}", file=out)
    print(f"{len(found):6}  open findings", file=out)
sys.exit(1 if found else 0)
