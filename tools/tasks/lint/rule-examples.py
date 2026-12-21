#!/usr/bin/env -S uv run --script --quiet
# SPDX-License-Identifier: MIT
# MISE description="Ask TypeSafe Jev which sentences of the changed rules no example shows (exit 1 if there is one), and which steps have more than one check (printed only)"
# /// script
# requires-python = ">=3.14"
# dependencies = ["gherkin-official==43.1.0"]
# ///
"""Two questions about the business rules that a pattern cannot answer, for TypeSafe Jev.

    mise run lint:rule-examples                     # the feature files that differ from HEAD
    mise run lint:rule-examples -- --all            # all the feature files
    mise run lint:rule-examples -- viewer/src/test/rules/catalogue/places.feature

The task prints its findings. It exits with status 1 if at least one sentence has no example that
shows it. A step with more than one check is only printed: a score is a probability, and some of
these findings are false alarms. Without TYPESAFE_API_KEY the task does nothing and exits with
status 0. It sends the text of the rules to TypeSafe.

The task asks about the sentences of a rule only if the rule has at least one example. A rule
with no example is not a finding here, because RulesCheckTest fails the build for it.
"""

import argparse
import json
import os
import re
import subprocess
import sys
from concurrent.futures import ThreadPoolExecutor
from enum import Enum
from pathlib import Path

from gherkin.parser import Parser

RULES = "viewer/src/test/rules"
# Below this, 33 of 34 sentences had no example that shows them (8 December 2026)
NOT_SHOWN = 0.2
# Above this, a step with one state in two words ("is in force and does not apply yet") passes
MORE_THAN_ONE = 0.8
SHOWN = "Does at least one of the examples show what sentence {n} of the statement says?"
ONE_CHECK = "Does step {n} have more than one action or more than one check?"
CHECKS = {
    "true": "Two or more separate actions or checks in one step. Example: "
    '"Then the page shows the act and the link goes to the first text."',
    "false": "One action or one check. Example: "
    '"Then the page shows the title and the number of the act."',
}


class Kind(Enum):
    """The kind of a finding. Only NO_EXAMPLE makes the task exit with status 1."""

    NO_EXAMPLE = "no example shows the sentence"
    MANY_CHECKS = "more than one check in the step"


def sentences(description: str) -> list[str]:
    """The sentences of the statement of a rule, each paragraph on one line."""
    found = []
    for paragraph in re.split(r"\n\s*\n", description.strip()):
        line = " ".join(paragraph.split())
        found += [s for s in re.split(r'(?<=[.!?])\s+(?=[A-Z"])', line) if s]
    return found


def rules(path: Path):
    """Each rule of a feature file: its line, name, sentences, Background steps and examples."""
    feature = Parser().parse(path.read_text(encoding="utf-8"))["feature"]
    shared = [s for c in feature["children"] if "background" in c for s in c["background"]["steps"]]
    for child in feature["children"]:
        rule = child.get("rule")
        if not rule:
            continue
        given = shared + [
            s for c in rule["children"] if "background" in c for s in c["background"]["steps"]
        ]
        examples = [c["scenario"] for c in rule["children"] if "scenario" in c]
        yield (
            rule["location"]["line"],
            rule["name"],
            sentences(rule["description"]),
            given,
            examples,
        )


def row_of(row) -> str:
    return "  | " + " | ".join(cell["value"] for cell in row["cells"]) + " |"


def step_of(step) -> str:
    """A step as the feature file has it: its text, then its data table or its text block."""
    lines = [f"{step['keyword']}{step['text']}"]
    lines += [row_of(row) for row in step.get("dataTable", {}).get("rows", [])]
    if "docString" in step:
        lines.append(step["docString"]["content"])
    return "\n".join(lines)


def text_of(example, given) -> str:
    """An example with the Background steps before its own, and the rows of a Scenario Outline."""
    lines = [f"Example: {example['name']}"] + [step_of(s) for s in given + example["steps"]]
    for table in example.get("examples", []):
        lines += ["Examples:", row_of(table["tableHeader"])] + [
            row_of(row) for row in table["tableBody"]
        ]
    return "\n".join(lines)


def ask(request) -> dict:
    done = subprocess.run(
        ["jev", "run", "-"], input=json.dumps(request), capture_output=True, text=True, check=False
    )
    if done.returncode != 0:
        sys.exit(f"jev: {done.stderr.strip() or done.stdout.strip()}")
    return {key: answer["noul"] for key, answer in json.loads(done.stdout)["answers"].items()}


def findings(path: Path):
    """The findings for one feature file: the kind of each, and the line to print."""
    for line, name, statement, given, examples in rules(path):
        if statement and examples:
            numbered = "\n".join(f"{n}. {s}" for n, s in enumerate(statement, 1))
            shown = ask(
                {
                    "state": f"STATEMENT\n{numbered}\n\nEXAMPLES\n"
                    + "\n\n".join(text_of(example, given) for example in examples),
                    "questions": {
                        str(n): {"type": "noul", "instructions": SHOWN.format(n=n)}
                        for n in range(1, len(statement) + 1)
                    },
                }
            )
            for n, sentence in enumerate(statement, 1):
                if shown[str(n)] < NOT_SHOWN:
                    yield (
                        Kind.NO_EXAMPLE,
                        f'{path}:{line}: {name}: no example shows "{sentence}" ({shown[str(n)]:.2f})',
                    )
        steps = given + [step for example in examples for step in example["steps"]]
        if steps:
            more = ask(
                {
                    "state": "The steps of the examples of a business rule:\n"
                    + "\n".join(f"{n}. {s['text']}" for n, s in enumerate(steps, 1)),
                    "questions": {
                        str(n): {
                            "type": "noul",
                            "instructions": ONE_CHECK.format(n=n),
                            "criteria": CHECKS,
                        }
                        for n in range(1, len(steps) + 1)
                    },
                }
            )
            for n, step in enumerate(steps, 1):
                if more[str(n)] > MORE_THAN_ONE:
                    yield (
                        Kind.MANY_CHECKS,
                        f'{path}:{step["location"]["line"]}: {name}: more than one check in "{step["text"]}" ({more[str(n)]:.2f})',
                    )


def changed() -> list[Path]:
    names = subprocess.run(
        ["git", "diff", "--name-only", "--diff-filter=d", "HEAD", "--", f"{RULES}/**/*.feature"],
        capture_output=True,
        text=True,
        check=True,
    ).stdout.split()
    return [Path(name) for name in names]


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    parser.add_argument("files", nargs="*", type=Path)
    parser.add_argument("--all", action="store_true")
    args = parser.parse_args()
    if not os.environ.get("TYPESAFE_API_KEY"):
        print("lint:rule-examples: TYPESAFE_API_KEY is not set, so this task asks nothing")
        return
    os.chdir(os.environ.get("MISE_CONFIG_ROOT", "."))
    files = sorted(Path(RULES).rglob("*.feature")) if args.all else args.files or changed()
    with ThreadPoolExecutor(8) as pool:
        found = [item for items in pool.map(lambda f: list(findings(f)), files) for item in items]
    print("\n".join(line for _, line in found))
    print(f"lint:rule-examples: {len(found)} findings in {len(files)} feature files")
    if any(kind is Kind.NO_EXAMPLE for kind, _ in found):
        sys.exit(1)


if __name__ == "__main__":
    main()
