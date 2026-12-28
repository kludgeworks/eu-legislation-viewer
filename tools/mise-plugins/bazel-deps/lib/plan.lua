-- SPDX-License-Identifier: MIT
-- mise discards stdout, so the notes go to warn.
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

function M.plan(ctx, effects)
  local e = setmetatable(effects or {}, { __index = DEFAULTS })
  local cutoff = dates.cutoff(ctx)
  local read = pins.read(e.read("MODULE.bazel"))
  local names = pins.names(read)
  local skips = rules.load_skips(e.skips())
  local lock = e.read(LOCK)
  local repositories = registry.repositories(lock)
  local context = {
    skips = skips,
    -- Lock version 4 (rules_jvm_external 7.3) writes "group:artifact:version"; version 3 a map.
    lock_kotlin = lock:match('"org%.jetbrains%.kotlin:kotlin%-stdlib:([^":@]+)')
      or lock:match('"org%.jetbrains%.kotlin:kotlin%-stdlib"%s*:%s*{.-"version"%s*:%s*"([^"]+)"'),
  }
  local kotlins = {}
  function context.kotlin_of(v)
    kotlins[v] = kotlins[v] or { registry.boot_kotlin(v, e.fetch) }
    return kotlins[v][1]
  end
  function context.pinned(name)
    for _, pin in ipairs(read) do
      if pin.name == name then
        return pin.version
      end
    end
  end
  context.rules_java = context.pinned("rules_java")
  function context.bundled_error_prone(v)
    return registry.bundled_error_prone(v, e.fetch)
  end
  function context.contrib_error_prone(v)
    return registry.contrib_error_prone(v, e.fetch)
  end
  function context.boot_kotlin()
    local boot = context.chosen(BOOT)
    return boot and context.kotlin_of(boot.to) or context.lock_kotlin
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
  function context.offered(name)
    for i, pin in ipairs(read) do
      if pin.name == name then
        return (candidates(i))
      end
    end
  end
  -- Decided one time, because another pin can ask for it first.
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
