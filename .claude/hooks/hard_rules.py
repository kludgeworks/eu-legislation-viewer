#!/usr/bin/env python3
# SPDX-License-Identifier: MIT
"""Claude Code PreToolUse hook: refuse the commands that only the maintainer runs.

A hook runs before settings allow rules, so no permission mode or allow rule skips it. It refuses:
merging a pull request or marking it ready, pushing to main or master, and skipping the git hooks,
which check each commit message and signature. Everything else passes to Claude Code's own checks.
"""

import json
import re
import sys

RULES = [
    (re.compile(r"\bgh\s+pr\s+merge\b"), "the maintainer merges pull requests"),
    (
        re.compile(r"\bgh\s+pr\s+ready\b(?!.*--undo)"),
        "the maintainer marks pull requests ready",
    ),
    (
        re.compile(r"(?:^|\s)--no-verify\b"),
        "the git hooks check every commit and push: never skip them",
    ),
    (
        re.compile(r"(?:^|\s)HK=0\b"),
        "the git hooks check every commit and push: never turn hk off",
    ),
]
PUSH = re.compile(r"\bgit\b.*\bpush\b")
DEFAULT_BRANCH = re.compile(r"(?:^|[\s:+])(?:refs/heads/)?(?:main|master)(?=\s|$)")


def refusal(command: str) -> str | None:
    for part in re.split(r"&&|\|\||[;|\n]", command):
        for rule, why in RULES:
            if rule.search(part):
                return why
        if PUSH.search(part) and DEFAULT_BRANCH.search(part.split("push", 1)[1]):
            return "never push to the default branch: push your own branch and open a draft pull request"
    return None


def main() -> None:
    hook = json.load(sys.stdin)
    if hook.get("tool_name") not in ("Bash", "Monitor"):
        return
    command = str((hook.get("tool_input") or {}).get("command") or "")
    why = refusal(command)
    if why:
        decision = {
            "hookEventName": "PreToolUse",
            "permissionDecision": "deny",
            "permissionDecisionReason": f"Not allowed here: {why}.",
        }
        json.dump({"hookSpecificOutput": decision}, sys.stdout)


if __name__ == "__main__":
    main()
