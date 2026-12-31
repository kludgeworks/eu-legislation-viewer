<!-- SPDX-License-Identifier: MIT -->

# types-node

A vfox plugin for `mise deps upgrade`. It keeps `@types/node` in `viewer/package.json` on the
major of `node` in the `[tools]` table of `mise.toml`. Types of a later major let the scripts use
APIs that the node that runs them does not have.

## Run it

```sh
mise run deps:plugin                              # link the plugins into mise
mise deps upgrade types-node --dry-run --json     # the plan only
mise deps upgrade types-node                      # plan and apply
```

The plan proposes the newest `<major>.x.y` that is older than the release age. It also proposes
it when the pin is a range or has a different major. The apply writes the exact version and
updates `viewer/pnpm-lock.yaml`.

Run the command at the root of the repository: mise finds this provider only there. The group
`npm` in `mise.toml` excludes `@types/node`, so the upgrade pull requests do not propose a
different major. A manual `mise deps upgrade npm --bump` in `viewer/` does not use the groups,
and can propose a new major.

Tests: `bazel test //tools/mise-plugins/types-node:all`.
