<!-- SPDX-License-Identifier: MIT -->

# bazel-deps

A vfox plugin for `mise deps upgrade`. It plans and applies upgrades of the Bazel modules and the
Maven artifacts that `MODULE.bazel` pins. It is in this repository for now. It can move to a
repository of its own later.

- `hooks/deps_upgrade_plan.lua` gives the changes that it proposes (`lib/plan.lua`).
- `hooks/deps_upgrade_apply.lua` writes the changes that mise selected (`lib/apply.lua`).
- `lib/versions.lua` reads version strings, as `tools/build/upgrade_dependencies.py` does.

Link it into mise with `mise run deps:plugin`. Its tests run in Bazel, with LuaJIT (Lua 5.1, the
language in which mise runs plugins): `bazel test //tools/mise-plugins/bazel-deps:all`. Each
`test/*_test.lua` is a test. It gets `lib/` on `LUA_PATH`.

## How mise runs the hooks

Seen with mise 2026.12.16, a probe plugin and a disposable project with
`[deps.probe.upgrade] files = ["a.txt", "run.sh"]`. The plan proposed one change of `a.txt`.

1. **Working directory.** Each hook runs in a new temporary directory (mode 700), not in the
   project. The directory holds only the files of `files`: no `mise.toml` and no `.git`. A real
   run calls plan, then apply, then plan again in a third directory, on the result of apply. A
   dry run calls plan only.
2. **`MISE_DEPS_ROOT`** is the real root of the project, in plan and in apply.
3. **`ctx`** has the same keys in both hooks: `version` (1), `provider`, `files` (the list of
   `files`), `bump` (false), `packages` (empty), `cutoff` and `changes`. In plan, `changes` is
   empty. In apply, it holds the selected changes. One change has `path`, `name`, `from`, `to`,
   `breaking` (mise adds false) and `published_at`.
4. **`ctx.cutoff`** is a UTC time with `--minimum-release-age 7d`, seven days before the run (for
   example `2026-12-17T03:12:30.065789Z`). With `0s` and with no flag, it is JSON null, which
   Lua gets as a light userdata, not `nil`. Test it with `type(ctx.cutoff) == "string"`.
5. **File mode.** The copies keep the mode: `run.sh` is 755 in the temporary directories. After
   the copy-back, `run.sh` in the project is still 755 (`-rwxr-xr-x`) and holds the line that
   apply appended.
6. **PATH.** A hook gets the PATH of the caller. `git` and `bash` were on it.
7. **Failure.** When apply returns `false, "probe failure"`, mise exits with 1 and prints
   `mise ERROR runtime error: ...: probe failure` and then `running plugin bazel-deps-probe
   upgrade apply`. `a.txt` and `run.sh` in the project keep their bytes and their mode 755.

Text that plan writes to stdout does not show, also not with `--dry-run --json`. Text on stderr
shows. Write log lines to stderr.
