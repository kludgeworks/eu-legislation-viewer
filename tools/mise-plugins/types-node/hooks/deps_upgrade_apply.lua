-- SPDX-License-Identifier: MIT
function PLUGIN:DepsUpgradeApply(ctx)
  return require("types_node").apply(ctx)
end
