-- SPDX-License-Identifier: MIT
-- The hook writes only mise's copy of MODULE.bazel, never the real project.
local pins = require("pins")

local M = {}

-- The files that repin.bash writes back to WORK.
M.LOCKS = { "MODULE.bazel.lock", "tools/build/maven_install.json", "tools/build/pmd_maven_install.json" }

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
  run = function(script, root, work, locks)
    local words = { "bash", quote(script), quote(root), quote(work) }
    for _, lock in ipairs(locks) do
      words[#words + 1] = quote(lock)
    end
    words[#words + 1] = ">&2"
    require("cmd").exec(table.concat(words, " "))
  end,
  root = function()
    return os.getenv("MISE_DEPS_ROOT")
  end,
  warn = function(line)
    require("log").warn(line)
  end,
  -- pwd -P, because the inherited PWD can be wrong.
  cwd = function()
    return (require("cmd").exec("pwd -P"):gsub("%s+$", ""))
  end,
}

-- The first line of a failed repin that names the fault.
local function first_error(message)
  local text = tostring(message)
  return text:match("[^\n]*ERROR[^\n]*") or text:match("[^\n]+") or text
end

local function describe(change, message)
  return ("%s %s -> %s: %s"):format(change.name, change.from, change.to, first_error(message))
end

-- A repin can fail after it copied some lock files back, so a failed try restores them.
-- Thus each module that does not pin is skipped, and the others still go out.
function M.apply(ctx, effects)
  local e = setmetatable(effects or {}, { __index = DEFAULTS })
  local changes = ctx.changes or {}
  local ok, message = pcall(function()
    local root = e.root()
    assert(root and root ~= "", "MISE_DEPS_ROOT is not set")
    local original = e.read("MODULE.bazel")
    pins.rewrite(original, changes)
    local script, work = (e.plugin or RUNTIME.pluginDirPath) .. "/bin/repin.bash", e.cwd()
    local function try(set)
      local saved = {}
      for _, lock in ipairs(M.LOCKS) do
        saved[lock] = e.read(lock)
      end
      e.write("MODULE.bazel", pins.rewrite(original, set))
      local passed, why = pcall(e.run, script, root, work, M.LOCKS)
      if not passed then
        for _, lock in ipairs(M.LOCKS) do
          e.write(lock, saved[lock])
        end
      end
      return passed, why
    end
    local passed, why = try(changes)
    if passed then
      return
    end
    if #changes == 1 then
      error(describe(changes[1], why) .. "\n" .. tostring(why), 0)
    end
    local kept, skipped = {}, {}
    for _, change in ipairs(changes) do
      local set = {}
      for i, c in ipairs(kept) do
        set[i] = c
      end
      set[#set + 1] = change
      passed, why = try(set)
      if passed then
        kept = set
      else
        skipped[#skipped + 1] = describe(change, why)
      end
    end
    e.write("MODULE.bazel", pins.rewrite(original, kept))
    if #kept == 0 then
      error("no module could be pinned:\n" .. table.concat(skipped, "\n"), 0)
    end
    for _, line in ipairs(skipped) do
      e.warn("skipped " .. line)
    end
  end)
  if not ok then
    return false, tostring(message)
  end
  return true
end

return M
