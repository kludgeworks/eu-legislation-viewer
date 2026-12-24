<!-- SPDX-License-Identifier: MIT -->

# bazel-deps

A vfox plugin for `mise deps upgrade`. It upgrades the Bazel modules and the Maven artifacts that
`MODULE.bazel` pins.

- The plan hook (`lib/plan.lua`) proposes a version for each pin. With `--minimum-release-age`, it
  offers only versions whose `Last-Modified` date is before the cutoff.
- The apply hook (`lib/apply.lua`) writes the selected pins. Then `bin/repin.bash` pins
  `@maven`, `@pmd_maven` and `MODULE.bazel.lock` again in a disposable copy of the project.

## Run it

```sh
mise run deps:plugin                         # link the plugin into mise
mise deps upgrade bazel --dry-run --json     # the plan only
mise deps upgrade bazel                      # plan and apply
```

The workflow `.github/workflows/mise-upgrade.yml` runs it for the groups `maven` and `bazel` of
`mise.toml`. Tests: `bazel test //tools/mise-plugins/bazel-deps:all //tools/test/tasks:bazel_deps`.

## Skip a version

Add an entry to `.config/dependency-skips.pkl`. Pkl refuses an entry without a reason:

```pkl
skips: Listing<Skip> = new {
  new { artifact = "io.x:lib"; versions { ">=6.1.0, <6.1.2" }; reason = "breaks the build" }
}
```

When the pin is above every banned version, the plan says that the entry can be removed.
