-- SPDX-License-Identifier: MIT
-- Writes the changes that mise selected into its temporary copies of the files: the new pins into
-- MODULE.bazel, then bin/repin.bash pins Maven and the lock file again from a disposable copy of
-- the project. mise copies the result back. The hook never writes the real project.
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
  -- Bazel and the repin never get the token of the GitHub App.
  run = function(script, root, work)
    require("cmd").exec(table.concat({ "env", "-u", "GITHUB_TOKEN", "-u", "GH_TOKEN", "bash", quote(script), quote(root), quote(work), ">&2" }, " "))
  end,
  root = function()
    return os.getenv("MISE_DEPS_ROOT")
  end,
  -- The shell finds the working directory again when the inherited PWD is not true.
  cwd = function()
    return (require("cmd").exec("pwd -P"):gsub("%s+$", ""))
  end,
}

-- effects: read, write, run, root, cwd and plugin (the plugin directory). Tests give fakes.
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
