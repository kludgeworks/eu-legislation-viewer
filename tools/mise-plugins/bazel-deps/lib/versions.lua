-- SPDX-License-Identifier: MIT
-- Reads version strings, as the Python planner that this plugin replaced did. Versions stay
-- strings: only the comparison uses numbers.
local M = {}

-- A release has one to three numeric parts and nothing more (RELEASE).
function M.is_release(v)
  return v:match("^%d+$") ~= nil or v:match("^%d+%.%d+$") ~= nil or v:match("^%d+%.%d+%.%d+$") ~= nil
end

-- The three numeric parts of a release, with 0 for each part that is not there.
function M.numbers(v)
  local parts = {}
  for part in v:gmatch("[^.]+") do
    parts[#parts + 1] = tonumber(part)
  end
  for i = #parts + 1, 3 do
    parts[i] = 0
  end
  return parts
end

-- "date" for 20240101.1, "year" for 2024.1, else "release" (version_scheme).
function M.scheme(v)
  local first = v:match("^[^.]*")
  local century = first:sub(1, 2)
  local recent = century == "19" or century == "20"
  if #first == 8 and recent then
    return "date"
  end
  if #first == 4 and recent then
    return "year"
  end
  return "release"
end

-- True when release a is above release b.
function M.newer(a, b)
  local x, y = M.numbers(a), M.numbers(b)
  for i = 1, math.max(#x, #y) do
    local p, q = x[i] or 0, y[i] or 0
    if p ~= q then
      return p > q
    end
  end
  return false
end

-- The highest release of a list, or nil for an empty list.
function M.max(list)
  local best
  for _, v in ipairs(list) do
    if best == nil or M.newer(v, best) then
      best = v
    end
  end
  return best
end

return M
