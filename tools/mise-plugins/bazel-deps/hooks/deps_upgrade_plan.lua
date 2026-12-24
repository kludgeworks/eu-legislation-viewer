-- SPDX-License-Identifier: MIT
function PLUGIN:DepsUpgradePlan(ctx)
  return require("plan").plan(ctx)
end
