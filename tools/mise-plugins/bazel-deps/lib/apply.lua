-- SPDX-License-Identifier: MIT
-- The hook writes only mise's copy of MODULE.bazel, never the real project.
local pins = require("pins")

local M = {}

local function quote(s)
  return "'" .. s:gsub("'", "'\\''") .. "'"
end

local DEFAULTS = {
  read = function(path)
    local file = assert(io.open(path, "rb"))
    local text = file:read("*a")
    file:close()
    return text
  end,
  write = function(path, text)
    local file = assert(io.open(path, "wb"))
    file:write(text)
    file:close()
  end,
  run = function(script, root, work)
    require("cmd").exec(table.concat({ "bash", quote(script), quote(root), quote(work), ">&2" }, " "))
  end,
  root = function()
    return os.getenv("MISE_DEPS_ROOT")
  end,
  -- pwd -P, because the inherited PWD can be wrong.
  cwd = function()
    return (require("cmd").exec("pwd -P"):gsub("%s+$", ""))
  end,
}

function M.apply(ctx, effects)
  local e = setmetatable(effects or {}, { __index = DEFAULTS })
  local ok, message = pcall(function()
    local root = e.root()
    assert(root and root ~= "", "MISE_DEPS_ROOT is not set")
    e.write("MODULE.bazel", pins.rewrite(e.read("MODULE.bazel"), ctx.changes or {}))
    e.run((e.plugin or RUNTIME.pluginDirPath) .. "/bin/repin.bash", root, e.cwd())
  end)
  if not ok then
    return false, tostring(message)
  end
  return true
end

return M
