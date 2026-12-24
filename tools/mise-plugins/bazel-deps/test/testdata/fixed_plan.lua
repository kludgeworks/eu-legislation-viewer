-- SPDX-License-Identifier: MIT
-- A plan for tests, in place of lib/plan.lua. FIXED_PLAN holds "NAME=TO NAME=TO", NAME a plan name.
-- "NAME=TO!" is a breaking change. It proposes each pair whose pin is not TO already.
local pins = require("pins")

local M = {}

function M.plan(ctx)
  local read = pins.read(assert(io.open("MODULE.bazel", "rb")):read("*a"))
  local names = pins.names(read)
  local wanted = {}
  for name, to, bang in (os.getenv("FIXED_PLAN") or ""):gmatch("([^%s=]+)=([^%s!]+)(!?)") do
    wanted[name] = { to = to, breaking = bang == "!" }
  end
  local changes, seen = {}, {}
  for i, pin in ipairs(read) do
    local want = wanted[names[i]]
    if want and not seen[names[i]] and pin.version ~= want.to then
      seen[names[i]] = true
      changes[#changes + 1] =
        { path = "MODULE.bazel", name = names[i], from = pin.version, to = want.to, breaking = want.breaking }
    end
  end
  return changes
end

return M
