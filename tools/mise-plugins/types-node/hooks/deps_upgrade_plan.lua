-- SPDX-License-Identifier: MIT
function PLUGIN:DepsUpgradePlan(ctx)
  return require("types_node").plan(ctx)
end
