-- SPDX-License-Identifier: MIT
-- Reads and rewrites the version pins of MODULE.bazel: text in, text or tables out. A pin is a
-- bazel_dep line or a full Maven coordinate at the start of a line (BAZEL_PINS of
-- the Python planner that this plugin replaced).
local M = {}

-- Each pattern captures the name, the start of the version, the version and the position after it.
local PATTERNS = {
  { kind = "module", pattern = '^bazel_dep%(name = "([%w_.%-]+)", version = "()([^"%s:]+)()"' },
  { kind = "maven", pattern = '^[ \t]*"([%w_.%-]+:[%w_.%-]+):()([^"%s:]+)()"' },
}

-- The pins in file order. first and after are the byte positions of the version.
local function scan(text)
  local found = {}
  local line = 1
  while line do
    for _, p in ipairs(PATTERNS) do
      local start, _, name, first, version, after = text:find(p.pattern, line)
      if start then
        found[#found + 1] = { kind = p.kind, name = name, version = version, first = first, after = after }
        break
      end
    end
    local newline = text:find("\n", line, true)
    line = newline and newline + 1
  end
  return found
end

function M.read(text)
  local pins = {}
  for i, pin in ipairs(scan(text)) do
    pins[i] = { kind = pin.kind, name = pin.name, version = pin.version }
  end
  return pins
end

-- The plan name of each pin, in the order of the pins. A name that is pinned at more than one version
-- gets @VERSION, because mise allows one change for each file and name.
function M.names(pins)
  local first, several = {}, {}
  for _, pin in ipairs(pins) do
    first[pin.name] = first[pin.name] or pin.version
    several[pin.name] = several[pin.name] or first[pin.name] ~= pin.version
  end
  local names = {}
  for i, pin in ipairs(pins) do
    names[i] = several[pin.name] and pin.name .. "@" .. pin.version or pin.name
  end
  return names
end

-- The text with each change made: { name (plan name), from, to }. Only the version strings change.
function M.rewrite(text, changes)
  local pins = scan(text)
  local names = M.names(pins)
  local out, copied, matched = {}, 1, {}
  for i, pin in ipairs(pins) do
    for c, change in ipairs(changes) do
      if change.name == names[i] and change.from == pin.version then
        matched[c] = true
        out[#out + 1] = text:sub(copied, pin.first - 1)
        out[#out + 1] = change.to
        copied = pin.after
        break
      end
    end
  end
  for c, change in ipairs(changes) do
    if not matched[c] then
      error("stale pin: " .. change.name, 0)
    end
  end
  out[#out + 1] = text:sub(copied)
  return table.concat(out)
end

return M
