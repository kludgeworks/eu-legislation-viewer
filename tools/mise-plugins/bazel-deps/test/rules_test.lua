-- SPDX-License-Identifier: MIT
local rules = require("rules")

local function check(name, actual, expected)
  if actual ~= expected then
    io.stderr:write(name .. ": expected " .. tostring(expected) .. ", got " .. tostring(actual) .. "\n")
    os.exit(1)
  end
end

-- One entry for "lib"; a key of extra replaces a key of the entry, and false removes it.
local function load(list, extra)
  local e = { artifact = "lib", versions = list, reason = "why" }
  for k, v in pairs(extra or {}) do
    e[k] = v or nil
  end
  return rules.load_skips({ e })
end

local exact = load({ "6.1.0" })
check("exact skips 6.1.0", rules.skip_for(exact, "lib", "6.1.0") ~= nil, true)
check("exact keeps 6.0.3", rules.skip_for(exact, "lib", "6.0.3"), nil)
check("exact keeps other", rules.skip_for(exact, "other", "6.1.0"), nil)

local range = load({ "2.0.0", ">=6.1.0, <6.1.2" })
for v, bans in pairs({ ["2.0.0"] = true, ["6.0.9"] = false, ["6.1.0"] = true, ["6.1.1"] = true, ["6.1.2"] = false }) do
  check("range bans " .. v, rules.skip_for(range, "lib", v) ~= nil, bans)
end

local invalid = {
  ["cannot read version '~6.1'"] = { { "~6.1" } },
  ["cannot read version '6.1.0, <6.2'"] = { { "6.1.0, <6.2" } },
}
for message, case in pairs(invalid) do
  local ok, err = pcall(load, case[1], case[2])
  check("fails: " .. message, not ok and err:find(message, 1, true) ~= nil, true)
end

for _, c in ipairs({
  { "6.1.0", "6.1.0", false },
  { "6.1.0", "6.2.0", true },
  { ">=6.1.0, <6.1.2", "6.1.1", false },
  { ">=6.1.0, <6.1.2", "6.1.2", true },
  { ">=6.1.0", "9.0.0", false },
}) do
  check("stale " .. c[1] .. " at " .. c[2], rules.stale(load({ c[1] })[1], c[2]), c[3])
end

-- The change as "to breaking" (nil for none), and the notes joined by new lines.
-- contrib (the pin that refaster-runner follows) is at 0.25.0 and can go to 0.26.0, 0.28.0 or 0.32.0.
local function choose(name, current, candidates, skips, kotlin, offered)
  local context = {
    offered = function()
      return offered
    end,
    skips = skips or {},
    rules_java = "9.6.1",
    bundled_error_prone = function()
      return "2.41.0"
    end,
    contrib_error_prone = function(v)
      return v == "0.26.0" and "2.41.0" or "2.42.0"
    end,
    boot_kotlin = function()
      return kotlin
    end,
  }
  function context.chosen(n)
    return (rules.choose({ name = n, version = "0.25.0" }, { "0.26.0", "0.28.0", "0.32.0" }, context))
  end
  local change, notes = rules.choose({ name = name, version = current }, candidates, context)
  return change and (change.to .. " " .. tostring(change.breaking)), table.concat(notes, "\n")
end

-- 6.1.1 is banned also: the note names the newest banned release.
local skips = load({ "6.1.0", "6.1.1" }, { artifact = "io.x:lib", reason = "broken" })
local to, notes = choose("io.x:lib", "6.0.1", { "6.1.1", "6.0.3", "6.1.0" }, skips)
check("skip offers 6.0.3", to .. " | " .. notes, "6.0.3 false | io.x:lib@6.1.1: broken")
to, notes = choose("com.github.luben:zstd-jni", "1.5.7-4", { "1.5.7-5", "1.5.8" })
check(
  "zstd-jni gets nothing",
  tostring(to) .. " | " .. notes,
  "nil | com.github.luben:zstd-jni@1.5.7-4: unsupported version format"
)
to, notes = choose("io.x:lib", "1.2.0", { "20240101.1", "1.3.0" })
check(
  "date scheme left out",
  to .. " | " .. notes,
  "1.3.0 false | io.x:lib@20240101.1: different version scheme from 1.2.0"
)
local contrib = "tech.picnic.error-prone-support:error-prone-contrib"
to, notes = choose(contrib, "0.25.0", { "0.26.0", "0.28.0", "0.27.0" })
check(
  "contrib held",
  to .. " | " .. notes,
  "0.26.0 false | " .. contrib .. "@0.28.0: built on Error Prone 2.42.0, rules_java has 2.41.0"
)
to = choose("tech.picnic.error-prone-support:refaster-runner", "0.25.0", { "0.26.0", "0.32.0" })
check("refaster-runner follows contrib", to, "0.26.0 false")
check(
  "refaster-runner at contrib gets nothing",
  choose("tech.picnic.error-prone-support:refaster-runner", "0.26.0", { "0.32.0" }),
  nil
)
-- contrib moves only to a version that refaster-runner may take also; else both stay.
local runner = "tech.picnic.error-prone-support:refaster-runner"
local cases = {
  ["runner too new"] = { {}, { "0.32.0" } },
  ["runner skipped"] = { load({ "0.26.0" }, { artifact = runner, reason = "broken" }), nil },
}
for label, c in pairs(cases) do
  check(label .. ": contrib held", choose(contrib, "0.25.0", { "0.26.0" }, c[1], nil, c[2]), nil)
  check(label .. ": runner held", choose(runner, "0.25.0", { "0.26.0" }, c[1], nil, c[2]), nil)
end
check("runner offered: contrib moves", choose(contrib, "0.25.0", { "0.26.0" }, nil, nil, { "0.26.0" }), "0.26.0 false")
for _, name in ipairs({ "rules_kotlin", "org.jetbrains.kotlin:kotlin-compose-compiler-plugin-embeddable" }) do
  to, notes = choose(name, "2.4.21", { "2.4.21", "2.5.0" }, nil, "2.4.21")
  check(
    name .. " held at Boot Kotlin",
    tostring(to) .. " | " .. notes,
    "nil | " .. name .. "@2.5.0: Spring Boot manages Kotlin 2.4.21"
  )
  check(
    name .. " at Boot Kotlin 2.5.0",
    choose(name, "2.4.21", { "2.4.30", "2.5.0", "2.5.1" }, nil, "2.5.0"),
    "2.5.0 false"
  )
end
check("saxon minor", choose("net.sf.saxon:Saxon-HE", "12.10", { "12.11", "13.1" }), "12.11 false")
check("saxon no major", choose("net.sf.saxon:Saxon-HE", "12.10", { "13.1" }), nil)
check("minor before major", choose("io.x:lib", "2.1.0", { "2.2.0", "3.0.0" }), "2.2.0 false")
check("major only is breaking", choose("io.x:lib", "2.1.0", { "3.0.0", "2.0.9" }), "3.0.0 true")

print("rules_test: ok")
