<!-- SPDX-License-Identifier: MIT -->

# bazel-deps

A vfox plugin for `mise deps upgrade`. It plans and applies upgrades of the Bazel modules and the
Maven artifacts that `MODULE.bazel` pins. It is in this repository for now. It can move to a
repository of its own later.

- `hooks/deps_upgrade_plan.lua` gives the changes that it proposes (`lib/plan.lua`).
- `hooks/deps_upgrade_apply.lua` writes the changes that mise selected (`lib/apply.lua`).
- `lib/versions.lua` reads version strings, as the Python planner that this plugin replaced did.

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

## Apply

mise copies the files of `files` into a temporary directory, runs apply there, and copies them back
only if the real files still have their bytes. So apply never writes the real project:

1. `lib/apply.lua` writes the selected versions into the copy of `MODULE.bazel`.
2. `bin/repin.bash ROOT WORK` makes a disposable copy of the project (`MISE_DEPS_ROOT`): the
   tracked files and the untracked files that git does not ignore, through `tar`. Bazel cannot run
   in the hook's directory, which holds only four files. The copy gets the four files of the hook's
   directory. In the copy, with an output base of its own, it runs the pin of `@maven` and of
   `@pmd_maven` and `bazel mod deps --lockfile_mode=update`. Then it copies the three pinned files
   back into the hook's directory with `cp` onto the files, so they keep their mode. A trap stops
   the Bazel server and removes the copy and the output base, also on failure.
3. When a step fails, apply returns `false` and the message. mise then writes nothing.

`test/real_apply.bash` runs this for real in a throwaway copy, with the plan of
`test/testdata/fixed_plan.lua`. With mise 2026.12.16 it showed:

- The modes stay: `tools/build/maven_install.json` is 755 before and after, the others 644.
- A change of Maven pins only does not change `MODULE.bazel.lock`, because the lock file does not
  record the maven extension.
- PMD 7.30.0 asks for Saxon 12.10, so a lower Saxon 12 pin resolves to 12.10.
  `pmd_maven_install.json` names the pin only under `conflict_resolution`.
- When Bazel fails (case 2: a `.bazelversion` that does not exist), mise exits with 1 and the four
  files keep their bytes and their modes. No copy and no output base stay in the temporary
  directory.

## Release dates

With `--minimum-release-age`, mise gives a cutoff, and the plan offers only a version that was
published before it. `lib/dates.lua` reads the date from a `Last-Modified` header, with no token:

- **Maven:** of `GROUP/ARTIFACT/VERSION/ARTIFACT-VERSION.pom`, in the first repository of
  `tools/build/maven_install.json` that has the file.
- **Bazel Central Registry:** of `https://bcr.bazel.build/modules/NAME/VERSION/source.json`, 30 to
  90 seconds after the commit that added the version. A later change of the file gives a later
  date than the first publication, so the offer comes later.

The plan does not offer a version without a date, and writes one line on stderr. When mise gives
no cutoff, the plan asks for no date.

## In CI

The workflow `.github/workflows/mise-upgrade.yml` runs the plugin for two groups of
`[upgrade_prs]` in `mise.toml`:

1. `maven` takes the Maven pins (`bazel = ["*:*"]`).
2. `bazel` takes the Bazel modules (`bazel = ["*"]`).

A package goes to the first group whose glob matches it. `*` also matches a Maven coordinate, so
`maven` must stand above `bazel`.

The job has four steps before the step of `jdx/mise-action/upgrade`:

1. `actions/checkout` gets the plugin.
2. `jdx/mise-action` installs mise, with the same version as the upgrade action.
3. `mise plugins link --force bazel-deps` links the plugin with an absolute path. mise must know
   the plugin before it plans.
4. `./.github/actions/bazel` restores Bazel's caches and writes `~/.bazelrc`, because the apply
   hook runs Bazel. Bazel itself is the mise tool `github:bazelbuild/bazelisk`.

The upgrade action makes its own checkout after these steps. The link and the caches are outside
the workspace, so they stay. The apply hook runs Bazel in the job that holds the token of the App.

After a change of the workflow, start the first run by hand, with `groups` set to `maven,bazel`.
