-- SPDX-License-Identifier: MIT
-- Decides which version the plan may offer for a pin, as the Python planner that this plugin
-- replaced did. The release age is not a rule here: the plan hook removes young versions first.
local versions = require("versions")

local M = {}

local KEYS = { artifact = true, versions = true, reason = true }
local CONTRIB = "tech.picnic.error-prone-support:error-prone-contrib"
local RUNNER = "tech.picnic.error-prone-support:refaster-runner"
local SAXON = "net.sf.saxon:Saxon-HE"
-- The Kotlin compiler of rules_kotlin and the Compose compiler plugin must be the Kotlin of Spring Boot.
local KOTLIN = { rules_kotlin = true, ["org.jetbrains.kotlin:kotlin-compose-compiler-plugin-embeddable"] = true }

-- ">", "=" or "<" when release a is above, equal to or below release b.
local function compare(a, b)
  return versions.newer(a, b) and ">" or (versions.newer(b, a) and "<" or "=")
end

-- For each operator, the results of compare that it accepts.
local ACCEPTS = { ["=="] = "=", [">="] = ">=", [">"] = ">", ["<="] = "<=", ["<"] = "<" }

-- Fails with the message for the entry of label when ok is false.
local function need(ok, label, message)
  return ok or error(label .. ": " .. message, 0)
end

-- The comparators of one item of versions. In a range, each comparator has an operator.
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

-- The entries, each with terms: a list of comparator lists. Fails on an entry that is not valid.
function M.load_skips(entries)
  for _, entry in ipairs(entries) do
    local label = "skip for " .. tostring(entry.artifact or "?")
    for key in pairs(entry) do
      need(KEYS[key], label, "unknown key " .. tostring(key))
    end
    for _, key in ipairs({ "artifact", "reason" }) do
      need(type(entry[key]) == "string" and entry[key]:match("%S"), label, "needs a non-empty " .. key)
    end
    local list = entry.versions
    local ok = type(list) == "table" and #list > 0
    for _, v in ipairs(ok and list or {}) do
      ok = ok and type(v) == "string"
    end
    need(ok, label, "needs versions, a list of strings")
    entry.terms = {}
    for i, v in ipairs(list) do
      entry.terms[i] = parse(label, v)
    end
  end
  return entries
end

-- The entry that bans name at version, or nil. All the comparators of an item must match.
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

-- The reason to hold a contrib version: Error Prone in rules_java's JavaBuilder is older than the
-- one that contrib is built on, and it fails to load.
local function hold(name, v, context)
  local bundled = name == CONTRIB and context.bundled_error_prone(context.rules_java)
  local built_on = bundled and context.contrib_error_prone(v)
  return built_on and versions.newer(built_on, bundled) and ("built on Error Prone " .. built_on .. ", rules_java has " .. bundled)
end

-- The one change to offer for a pin ({ to, breaking }, or nil), and the notes for stderr.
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
    -- refaster-runner and error-prone-contrib are one release: the runner gets the version of contrib.
    local follow = context.chosen(CONTRIB)
    return follow and versions.newer(follow.to, current) and { to = follow.to, breaking = follow.breaking } or nil, notes
  end
  local kotlin = KOTLIN[name] and (context.boot_kotlin() or "unknown")
  local same, higher, banned, held, apart = {}, {}, {}, {}, nil
  for _, v in ipairs(candidates) do
    if versions.is_release(v) and versions.newer(v, current) then
      local entry = M.skip_for(context.skips, name, v)
      local reason = not entry and versions.scheme(v) == versions.scheme(current) and hold(name, v, context)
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
        -- PMD uses its own Saxon 12 engine (MODULE.bazel).
        higher[#higher + 1] = v
      end
    end
  end
  for _, entry in ipairs(context.skips) do
    if banned[entry] then
      note(banned[entry], entry.reason)
    end
  end
  if held.to then note(held.to, held.reason) end
  if apart then note(apart, "Spring Boot manages Kotlin " .. kotlin) end
  if #same > 0 then
    return { to = versions.max(same), breaking = false }, notes
  end
  return #higher > 0 and { to = versions.max(higher), breaking = true } or nil, notes
end

return M
