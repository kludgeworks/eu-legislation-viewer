#!/usr/bin/env bash
# SPDX-License-Identifier: MIT
#MISE description="Check that @types/node in viewer/package.json has the major of node in mise.toml"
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
if [[ ${types%%.*} != "$node" ]]; then
	die "@types/node must follow the major of node" "@types/node" "$types" node "$node"
fi
