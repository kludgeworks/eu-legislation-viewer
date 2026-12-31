#!/usr/bin/env bash
# SPDX-License-Identifier: MIT
#MISE description="Check that @types/node and its upgrade cap have the major of node in mise.toml"
#MISE quiet=true
# Bash 3.2+ only: that includes the Bash shipped with supported macOS versions.
set -euo pipefail

ui_prefix=lint:node-types
# shellcheck source=tools/lib/ui.bash
source "$(dirname "${BASH_SOURCE[0]}")/../../lib/ui.bash"

root=${REPO_ROOT:-$(cd "$(dirname "$0")/../../.." && pwd)}
cd "$root"

# Types of a later major let the scripts use APIs that the node that runs them does not have.
node=$(sed -n 's/^node = "\([0-9]*\).*/\1/p' mise.toml)
types=$(jq -r '.devDependencies["@types/node"] // empty' viewer/package.json)
[[ -n $node ]] || die "No node version in mise.toml"
[[ -n $types ]] || die "No @types/node in viewer/package.json"
# The cap of the upgrade pull requests, from the table of the npm group only.
cap=$(sed -n '/^\[upgrade_prs\.groups\.npm\]/,/^\[deps/s/^allowed_versions = .*"@types\/node" = "\([^"]*\)".*/\1/p' mise.toml)
[[ -n $cap ]] || die "No allowed_versions for @types/node in [upgrade_prs.groups.npm] of mise.toml"
if [[ ${types%%.*} != "$node" ]]; then
	die "@types/node must follow the major of node" "@types/node" "$types" node "$node"
fi
if [[ ${cap%%.*} != "$node" ]]; then
	die "The allowed_versions of @types/node in mise.toml must follow the major of node" allowed_versions "$cap" node "$node"
fi
