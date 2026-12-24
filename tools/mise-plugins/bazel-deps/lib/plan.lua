-- SPDX-License-Identifier: MIT
-- Finds the changes of the upgrade: for each pin of MODULE.bazel, the version that the rules offer
-- from the versions that are old enough. mise discards stdout, so the notes go to effects.warn.
local dates = require("dates")
local pins = require("pins")
local registry = require("registry")
local rules = require("rules")
local versions = require("versions")

local M = {}
local LOCK = "tools/build/maven_install.json"
local SKIPS = "tools/mise-plugins/bazel-deps/lib/skips.lua"

local DEFAULTS = {
  read = function(path) return assert(io.open(path, "rb")):read("*a") end,
  fetch = function(url) return registry.fetcher(require("http"))(url) end,
  head = function(url) return dates.header_fetcher(require("http"))(url) end,
  decode = function(text) return require("json").decode(text) end,
  warn = function(line) require("log").warn(line) end,
}

-- The versions that exist of a pin.
local function existing(pin, repositories, e)
  if pin.kind == "maven" then return registry.maven_versions(pin.name, repositories, e.fetch) end
  local body = e.fetch(("https://bcr.bazel.build/modules/%s/metadata.json"):format(pin.name))
  if body == nil then e.warn(pin.name .. ": not in the Bazel Central Registry: no update is offered") end
  return body and registry.module_versions(e.decode(body)) or {}
end

-- The versions without the plain releases above the pin that are younger than the cutoff or have
-- no date, and the date of each release that stays.
local function old_enough(pin, list, cutoff, repositories, e)
  local kept, dated = {}, {}
  for _, v in ipairs(list) do
    local ask = cutoff and versions.is_release(pin.version) and versions.is_release(v) and versions.newer(v, pin.version)
    local date = ask and (pin.kind == "maven" and dates.maven(pin.name, v, repositories, e.head)
      or pin.kind == "module" and dates.module(pin.name, v, e.head))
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

-- effects: read, fetch, head, decode and warn. Tests give fakes.
function M.plan(ctx, effects)
  local e = setmetatable(effects or {}, { __index = DEFAULTS })
  local cutoff = dates.cutoff(ctx)
  local read = pins.read(e.read("MODULE.bazel"))
  local names = pins.names(read)
  local repositories = registry.repositories(e.read(LOCK))
  local skips = {}
  for i, entry in ipairs(require("skips")) do
    skips[i] = { artifact = entry.artifact, versions = entry.versions, reason = entry.reason }
  end
  rules.load_skips(skips)
  local context = { skips = skips }
  for _, pin in ipairs(read) do
    context.rules_java = pin.name == "rules_java" and pin.version or context.rules_java
  end
  function context.bundled_error_prone(v) return registry.bundled_error_prone(v, e.fetch) end
  function context.contrib_error_prone(v) return registry.contrib_error_prone(v, e.fetch) end
  local known, changes = {}, {}
  for i, pin in ipairs(read) do
    known[pin.name] = known[pin.name] or existing(pin, repositories, e)
    local list, dated = old_enough(pin, known[pin.name], cutoff, repositories, e)
    local change, notes = rules.choose(pin, list, context)
    for _, line in ipairs(notes) do e.warn(line) end
    if change then
      changes[#changes + 1] = { path = "MODULE.bazel", name = names[i], from = pin.version, to = change.to,
        breaking = change.breaking, published_at = cutoff and dated[change.to] or nil }
    end
  end
  for _, entry in ipairs(skips) do
    local stale = nil
    for _, pin in ipairs(read) do
      if pin.name == entry.artifact then
        stale = stale ~= false and rules.stale(entry, pin.version)
      end
    end
    if stale then e.warn(entry.artifact .. ": entry can be removed from " .. SKIPS) end
  end
  return changes
end

return M
