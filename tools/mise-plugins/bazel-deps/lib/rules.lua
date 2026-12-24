-- SPDX-License-Identifier: MIT
local versions = require("versions")

local M = {}

local CONTRIB = "tech.picnic.error-prone-support:error-prone-contrib"
local RUNNER = "tech.picnic.error-prone-support:refaster-runner"
local SAXON = "net.sf.saxon:Saxon-HE"
local BOOT = "org.springframework.boot:spring-boot-dependencies"
-- These must use the Kotlin of Spring Boot.
local COMPANIONS = { "rules_kotlin", "org.jetbrains.kotlin:kotlin-compose-compiler-plugin-embeddable" }
local KOTLIN = {}
for _, name in ipairs(COMPANIONS) do
  KOTLIN[name] = true
end

local function compare(a, b)
  return versions.newer(a, b) and ">" or (versions.newer(b, a) and "<" or "=")
end

local ACCEPTS = { ["=="] = "=", [">="] = ">=", [">"] = ">", ["<="] = "<=", ["<"] = "<" }

local function need(ok, label, message)
  return ok or error(label .. ": " .. message, 0)
end

local function parse(label, text)
  local terms, plain = {}, false
  for part in (text .. ","):gmatch("([^,]*),") do
    local op, bound = part:match("^%s*([<>]?=?)%s*(%S+)%s*$")
    need(op ~= "=" and bound and versions.is_release(bound), label, "cannot read version '" .. text .. "'")
    plain = plain or op == ""
    terms[#terms + 1] = { op = op ~= "" and op or "==", bound = bound }
  end
  need(not plain or #terms == 1, label, "cannot read version '" .. text .. "'")
  return terms
end

function M.load_skips(entries)
  for _, entry in ipairs(entries) do
    entry.terms = {}
    for i, v in ipairs(entry.versions) do
      entry.terms[i] = parse("skip for " .. entry.artifact, v)
    end
  end
  return entries
end

function M.skip_for(skips, name, version)
  for _, entry in ipairs(skips) do
    for _, terms in ipairs(entry.artifact == name and entry.terms or {}) do
      local all = true
      for _, t in ipairs(terms) do
        all = all and ACCEPTS[t.op]:find(compare(version, t.bound), 1, true) ~= nil
      end
      if all then
        return entry
      end
    end
  end
end

-- True when the current version is above every version that the entry bans.
function M.stale(entry, current)
  for _, terms in ipairs(entry.terms) do
    local above = false
    for _, t in ipairs(terms) do
      local c = compare(current, t.bound)
      above = above or (t.op == "<" and c ~= "<") or ((t.op == "==" or t.op == "<=") and c == ">")
    end
    if not above then
      return false
    end
  end
  return true
end

-- An older Error Prone in rules_java's JavaBuilder cannot load a contrib built on a newer one.
local function hold(name, v, context)
  local bundled = name == CONTRIB and context.bundled_error_prone(context.rules_java)
  local built_on = bundled and context.contrib_error_prone(v)
  return built_on
    and versions.newer(built_on, bundled)
    and ("built on Error Prone " .. built_on .. ", rules_java has " .. bundled)
end

-- Boot waits until each Kotlin pin can move to the Kotlin of its BOM.
local function companion_refuses(name, v, context)
  local kotlin = name == BOOT and context.kotlin_of(v)
  if not kotlin or kotlin == context.lock_kotlin then
    return nil
  end
  for _, companion in ipairs(COMPANIONS) do
    local at = context.pinned(companion)
    local moves = at and versions.newer(kotlin, at) and not M.skip_for(context.skips, companion, kotlin)
    local can = not at or at == kotlin
    for _, o in ipairs(moves and context.offered(companion) or {}) do
      can = can or o == kotlin
    end
    if not can then
      return companion .. " cannot move to Kotlin " .. kotlin
    end
  end
end

local function runner_refuses(name, v, context)
  local entry = name == CONTRIB and M.skip_for(context.skips, RUNNER, v)
  local offered = name == CONTRIB and context.offered(RUNNER)
  if entry then
    return "refaster-runner " .. v .. ": " .. entry.reason
  end
  for _, o in ipairs(offered or {}) do
    if o == v then
      return nil
    end
  end
  return offered and ("refaster-runner " .. v .. " is not offered") or nil
end

function M.choose(pin, candidates, context)
  local name, current, notes = pin.name, pin.version, {}
  local function note(version, reason)
    notes[#notes + 1] = name .. "@" .. version .. ": " .. reason
  end
  if not versions.is_release(current) then
    note(current, "unsupported version format")
    return nil, notes
  end
  local major = versions.numbers(current)[1]
  if name == RUNNER then
    -- The runner and contrib have one version.
    local follow = context.chosen(CONTRIB)
    return follow and versions.newer(follow.to, current) and { to = follow.to, breaking = follow.breaking } or nil,
      notes
  end
  local kotlin = KOTLIN[name] and (context.boot_kotlin() or "unknown")
  local same, higher, banned, held, apart = {}, {}, {}, {}, nil
  for _, v in ipairs(candidates) do
    if versions.is_release(v) and versions.newer(v, current) then
      local entry = M.skip_for(context.skips, name, v)
      local reason = not entry
        and versions.scheme(v) == versions.scheme(current)
        and (hold(name, v, context) or runner_refuses(name, v, context) or companion_refuses(name, v, context))
      if versions.scheme(v) ~= versions.scheme(current) then
        note(v, "different version scheme from " .. current)
      elseif entry then
        banned[entry] = versions.max({ v, banned[entry] or v })
      elseif reason then
        held = (held.to and versions.newer(held.to, v)) and held or { to = v, reason = reason }
      elseif kotlin and v ~= kotlin then
        apart = versions.max({ v, apart or v })
      elseif versions.numbers(v)[1] == major then
        same[#same + 1] = v
      elseif not (name == SAXON and major == 12) then
        -- The Saxon 12 pin is the engine of PMD and stays on major 12.
        higher[#higher + 1] = v
      end
    end
  end
  for _, entry in ipairs(context.skips) do
    if banned[entry] then
      note(banned[entry], entry.reason)
    end
  end
  if held.to then
    note(held.to, held.reason)
  end
  if apart then
    note(apart, "Spring Boot manages Kotlin " .. kotlin)
  end
  if #same > 0 then
    return { to = versions.max(same), breaking = false }, notes
  end
  return #higher > 0 and { to = versions.max(higher), breaking = true } or nil, notes
end

return M
