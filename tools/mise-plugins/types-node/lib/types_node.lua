-- SPDX-License-Identifier: MIT
-- The only source of the major is node in the [tools] table of mise.toml.
local M = {}
local NAME = "@types/node"
local PACKAGE = "viewer/package.json"
local REGISTRY = "https://registry.npmjs.org/@types/node"
local PIN = '("@types/node"%s*:%s*")([^"]+)(")'

local function quote(s)
  return "'" .. s:gsub("'", "'\\''") .. "'"
end

local function trim(s)
  return (s:gsub("%s+$", ""))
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
  fetch = function(url)
    local response = require("http").get({ url = url })
    if response.status_code ~= 200 then
      error(url .. ": the registry returned " .. tostring(response.status_code))
    end
    return response.body
  end,
  exec = function(command)
    return require("cmd").exec(command)
  end,
  root = function()
    return os.getenv("MISE_DEPS_ROOT")
  end,
}

local function effects(given)
  return setmetatable(given or {}, { __index = DEFAULTS })
end

function M.node_major(toml)
  local section
  for line in (toml .. "\n"):gmatch("([^\n]*)\n") do
    section = line:match("^%[([^%]]+)%]") or section
    local major = section == "tools" and line:match('^node%s*=%s*"(%d+)')
    if major then
      return tonumber(major)
    end
  end
  error("No node version in [tools] of mise.toml")
end

local function parts(v)
  local a, b, c = v:match("^(%d+)%.(%d+)%.(%d+)$")
  return a and { tonumber(a), tonumber(b), tonumber(c) }
end

local function newer(a, b)
  local x, y = parts(a), parts(b)
  for i = 1, 3 do
    if x[i] ~= y[i] then
      return x[i] > y[i]
    end
  end
  return false
end

-- A full JSON decode of the packument (about 11 MB) is slow: the "time" map has each version and its date.
function M.newest(packument, major, cutoff)
  local times = packument:match('"time"%s*:%s*(%b{})') or error("No time map for " .. NAME)
  local best, date
  for v, t in times:gmatch('"([^"]+)"%s*:%s*"([^"]+)"') do
    local p = parts(v)
    if p and p[1] == major and (not cutoff or t:sub(1, 19) <= cutoff:sub(1, 19)) then
      if not best or newer(v, best) then
        best, date = v, t
      end
    end
  end
  return best, date
end

-- A pin that is a range, or that has a different major, is replaced also when it seems newer.
local function wanted(from, to, major)
  local p = parts(from)
  return to ~= from and (not p or p[1] ~= major or newer(to, from))
end

local function asked(packages)
  if not packages or #packages == 0 then
    return true
  end
  for _, p in ipairs(packages) do
    if p == NAME then
      return true
    end
  end
  return false
end

function M.plan(ctx, given)
  local e = effects(given)
  if not asked(ctx.packages) then
    return {}
  end
  local cutoff = type(ctx.cutoff) == "string" and ctx.cutoff or nil
  local major = M.node_major(e.read("mise.toml"))
  local _, from = e.read(PACKAGE):match(PIN)
  if not from then
    error("No " .. NAME .. " in " .. PACKAGE)
  end
  local to, date = M.newest(e.fetch(REGISTRY), major, cutoff)
  if not to or not wanted(from, to, major) then
    return {}
  end
  return { { path = PACKAGE, name = NAME, from = from, to = to, breaking = false, published_at = date } }
end

-- mise runs the hook in a copy of the project. mise x would first run [deps.node-modules], and its
-- frozen install refuses the changed package.json, so aube runs from its path.
function M.apply(ctx, given)
  local e = effects(given)
  local text = e.read(PACKAGE)
  for _, change in ipairs(ctx.changes or {}) do
    local found
    text, found = text:gsub(PIN, "%1" .. change.to .. "%3", 1)
    if found == 0 then
      return false, "No " .. NAME .. " in " .. PACKAGE
    end
  end
  e.write(PACKAGE, text)
  local aube = trim(e.exec(("mise -C %s which aube"):format(quote(e.root()))))
  local dir = trim(e.exec("pwd -P")) .. "/viewer"
  e.exec(("%s install --lockfile-only --dir %s >&2"):format(quote(aube), quote(dir)))
  return true
end

return M
