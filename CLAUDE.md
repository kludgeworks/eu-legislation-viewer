<!-- SPDX-License-Identifier: MIT -->

# Rules for coding agents

These rules are for Claude Code and other coding agents in this repository. The hook in
`.claude/hooks/hard_rules.py` refuses the commands that the first section forbids. The
[README](README.md) tells how to build and test.

## Pull requests

- Open each pull request as a draft: `gh pr create --draft`.
- Do not merge a pull request, and do not mark it ready. The maintainer does these steps.
- Do not push to `main`. Push your own branch with plain `git push`.
- Do not skip the git hooks: no `--no-verify`, no `HK=0`. The hooks check each commit message,
  and each commit's signature before a push.
- Write [conventional commit](https://www.conventionalcommits.org) messages, such as
  `fix(viewer): show the date of each version`.

## Plan first

- Start in plan mode. Show the plan, and change no file until the maintainer approves it.
- Divide large work into pull requests before you start. A reviewer must be able to read each pull
  request alone: keep it below 1,200 changed lines, tests included. Put generated files in a pull
  request of their own.
- When a pull request needs another pull request, put the two in one stack on GitHub.
- Ask the maintainer about scope, the approach and each step that you cannot undo. Decide the other
  details yourself, and say why in one line.

## Branches

- Give each branch a usual name: `feat/…`, `fix/…`, `docs/…`, `chore/…`.
- Agents can work in different clones of this repository at the same time. Before you make a branch,
  make sure that no branch with that name is on GitHub: `git ls-remote --heads origin <branch>`.

## Checks

- Run the tests of the code that you change. CI runs all the tests on each pull request.
