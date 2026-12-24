-- SPDX-License-Identifier: MIT
-- For each pin of MODULE.bazel, the version that the rules offer from the versions that are old
-- enough. mise discards stdout, so the notes go to effects.warn.
local dates = require("dates")
local pins = require("pins")
local registry = require("registry")
local rules = require("rules")
local versions = require("versions")

local M = {}
local LOCK = "tools/build/maven_install.json"
local SKIPS = ".config/dependency-skips.pkl"
local BOOT = "org.springframework.boot:spring-boot-dependencies"

local DEFAULTS = {
  read = function(path)
    return assert(io.open(path, "rb")):read("*a")
  end,
  fetch = function(url)
    return registry.fetcher(require("http"))(url)
  end,
  head = function(url)
    return dates.header_fetcher(require("http"))(url)
  end,
  decode = function(text)
    return require("json").decode(text)
  end,
  warn = function(line)
    require("log").warn(line)
  end,
  skips = function()
    local root = "'" .. os.getenv("MISE_DEPS_ROOT"):gsub("'", "'\\''") .. "'"
    local out = require("cmd").exec(("mise -C %s x -- pkl eval -f json %s"):format(root, SKIPS))
    return require("json").decode(out).skips
  end,
}

local function existing(pin, repositories, e)
  if pin.kind == "maven" then
    return registry.maven_versions(pin.name, repositories, e.fetch)
  end
  local body = e.fetch(("https://bcr.bazel.build/modules/%s/metadata.json"):format(pin.name))
  if body == nil then
    e.warn(pin.name .. ": not in the Bazel Central Registry: no update is offered")
  end
  return body and registry.module_versions(e.decode(body)) or {}
end

-- The versions without the plain releases above the pin that are younger than the cutoff or have
-- no date, and the date of each release that stays.
local function old_enough(pin, list, cutoff, repositories, e)
  local kept, dated = {}, {}
  for _, v in ipairs(list) do
    local ask = cutoff
      and versions.is_release(pin.version)
      and versions.is_release(v)
      and versions.newer(v, pin.version)
    local date = ask
      and (
        pin.kind == "maven" and dates.maven(pin.name, v, repositories, e.head)
        or pin.kind == "module" and dates.module(pin.name, v, e.head)
      )
    if not ask then
      kept[#kept + 1] = v
    elseif not date then
      e.warn(pin.name .. " " .. v .. ": no release date, not offered")
    elseif not dates.eligible(date, cutoff) then
      e.warn(pin.name .. " " .. v .. ": published " .. date .. ", younger than the release age")
    else
      kept[#kept + 1], dated[v] = v, date
    end
  end
  return kept, dated
end

-- Tests give fakes of the effects.
function M.plan(ctx, effects)
  local e = setmetatable(effects or {}, { __index = DEFAULTS })
  local cutoff = dates.cutoff(ctx)
  local read = pins.read(e.read("MODULE.bazel"))
  local names = pins.names(read)
  local skips = rules.load_skips(e.skips())
  local lock = e.read(LOCK)
  local repositories = registry.repositories(lock)
  local context = { skips = skips }
  for _, pin in ipairs(read) do
    context.rules_java = pin.name == "rules_java" and pin.version or context.rules_java
  end
  function context.bundled_error_prone(v)
    return registry.bundled_error_prone(v, e.fetch)
  end
  function context.contrib_error_prone(v)
    return registry.contrib_error_prone(v, e.fetch)
  end
  -- The Kotlin of the Spring Boot BOM that the plan selects, else of the lock (kotlin-stdlib).
  function context.boot_kotlin()
    local boot = context.chosen(BOOT)
    return boot and registry.boot_kotlin(boot.to, e.fetch)
      or lock:match('"org%.jetbrains%.kotlin:kotlin%-stdlib"%s*:%s*{.-"version"%s*:%s*"([^"]+)"')
  end
  local known, lists, decided = {}, {}, {}
  local function candidates(i)
    local pin = read[i]
    if lists[i] == nil then
      known[pin.name] = known[pin.name] or existing(pin, repositories, e)
      lists[i] = { old_enough(pin, known[pin.name], cutoff, repositories, e) }
    end
    return lists[i][1], lists[i][2]
  end
  -- The candidates of the first pin with name, or nil when MODULE.bazel does not pin it.
  function context.offered(name)
    for i, pin in ipairs(read) do
      if pin.name == name then
        return (candidates(i))
      end
    end
  end
  -- The change of pin i (false for none), decided one time: another pin can ask for it first.
  local function decide(i)
    local pin = read[i]
    if decided[i] == nil then
      local list, dated = candidates(i)
      local change, notes = rules.choose(pin, list, context)
      for _, line in ipairs(notes) do
        e.warn(line)
      end
      decided[i] = change
          and {
            path = "MODULE.bazel",
            name = names[i],
            from = pin.version,
            to = change.to,
            breaking = change.breaking,
            published_at = cutoff and dated[change.to] or nil,
          }
        or false
    end
    return decided[i] or nil
  end
  function context.chosen(name)
    for i, pin in ipairs(read) do
      if pin.name == name then
        return decide(i)
      end
    end
  end
  -- A pin that MODULE.bazel names two times gives one row.
  local changes, seen = {}, {}
  for i in ipairs(read) do
    local row = decide(i)
    local key = row and table.concat({ row.path, row.name, row.to }, "\0")
    if row and not seen[key] then
      seen[key], changes[#changes + 1] = true, row
    end
  end
  for _, entry in ipairs(skips) do
    local stale = nil
    for _, pin in ipairs(read) do
      if pin.name == entry.artifact then
        stale = stale ~= false and rules.stale(entry, pin.version)
      end
    end
    if stale then
      e.warn(entry.artifact .. ": entry can be removed from " .. SKIPS)
    end
  end
  return changes
end

return M
