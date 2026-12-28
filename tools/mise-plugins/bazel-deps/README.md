<!-- SPDX-License-Identifier: MIT -->

# bazel-deps

A vfox plugin for `mise deps upgrade`. It upgrades the Bazel modules and the Maven artifacts that
`MODULE.bazel` pins.

## Run it

```sh
mise run deps:plugin                         # link the plugin into mise
mise deps upgrade bazel --dry-run --json     # the plan only
mise deps upgrade bazel                      # plan and apply
```

When the repin of all the changes fails, the plugin tries the changes one at a time. It skips
each module that does not pin, and writes a warning with its versions and the first error line.
The pull request then has the other modules. If no module pins, the apply fails, and mise reports
the group as failed after the other groups ran.

Tests: `bazel test //tools/mise-plugins/bazel-deps:all //tools/test/tasks:bazel_deps`.

## Skip a version

Add an entry to `.config/dependency-skips.pkl`:

```pkl
skips: Listing<Skip> = new {
  new { artifact = "io.x:lib"; versions { ">=6.1.0, <6.1.2" }; reason = "breaks the build" }
}
```
