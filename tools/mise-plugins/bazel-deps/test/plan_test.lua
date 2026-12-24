-- SPDX-License-Identifier: MIT
package.loaded.skips = { { artifact = "rules_shell", versions = { "0.9.0" }, reason = "old" } }
local plan = require("plan")
local function check(name, actual, expected)
  assert(actual == expected, name .. ": expected " .. tostring(expected) .. ", got " .. tostring(actual))
end
local MAVEN = "https://repo1.maven.org/maven2/"
local MODULE = [[bazel_dep(name = "rules_java", version = "9.9.0")
bazel_dep(name = "rules_shell", version = "0.10.0")
  "com.uber.nullaway:nullaway:0.14.4",
  "net.sf.saxon:Saxon-HE:13.1",
  "net.sf.saxon:Saxon-HE:12.10",]]
local function metadata(list)
  return "<versioning><versions><version>" .. table.concat(list, "</version><version>") .. "</version></versions>"
end
local BODIES = {
  ["https://bcr.bazel.build/modules/rules_java/metadata.json"] = { versions = { "9.9.0", "9.10.0", "9.11.0" } },
  ["https://bcr.bazel.build/modules/rules_shell/metadata.json"] = { versions = { "0.9.0", "0.10.0" } },
  [MAVEN .. "com/uber/nullaway/nullaway/maven-metadata.xml"] = metadata({ "0.14.4", "0.14.5", "0.15.0" }),
  [MAVEN .. "net/sf/saxon/Saxon-HE/maven-metadata.xml"] = metadata({ "12.10", "12.11", "13.1", "14.0" }),
}
local OLD, YOUNG = "Mon, 16 Nov 2026 23:15:08 GMT", "Tue, 22 Dec 2026 10:00:00 GMT"
local DATES = {
  ["https://bcr.bazel.build/modules/rules_java/9.10.0/source.json"] = OLD,
  ["https://bcr.bazel.build/modules/rules_java/9.11.0/source.json"] = YOUNG,
  [MAVEN .. "com/uber/nullaway/nullaway/0.14.5/nullaway-0.14.5.pom"] = OLD,
  [MAVEN .. "net/sf/saxon/Saxon-HE/12.11/Saxon-HE-12.11.pom"] = OLD,
  [MAVEN .. "net/sf/saxon/Saxon-HE/14.0/Saxon-HE-14.0.pom"] = YOUNG,
}

-- The rows as "NAME FROM>TO BREAKING PUBLISHED" lines, the URLs asked for a date and the notes.
local function run(cutoff, module)
  local asked, notes = {}, {}
  local rows = plan.plan({ cutoff = cutoff }, {
    read = function(path) return path == "MODULE.bazel" and (module or MODULE) or '{"repositories": {"' .. MAVEN .. '": ["x"]}}' end,
    fetch = function(url) return BODIES[url] end,
    head = function(url) table.insert(asked, url) return DATES[url] and { ["last-modified"] = DATES[url] } end,
    decode = function(body) return body end,
    warn = function(line) notes[#notes + 1] = line end,
  })
  local lines = {}
  for _, r in ipairs(rows) do
    lines[#lines + 1] = ("%s %s>%s %s %s"):format(r.name, r.from, r.to, tostring(r.breaking), tostring(r.published_at))
      .. (r.path == "MODULE.bazel" and "" or " in " .. r.path)
  end
  return table.concat(lines, "\n"), " " .. table.concat(asked, " ") .. " ", "\n" .. table.concat(notes, "\n") .. "\n"
end

local function count(text, line) return select(2, text:gsub("\n" .. line:gsub("%p", "%%%0") .. "\n", "")) end

local NO_CUTOFF = [[rules_java 9.9.0>9.11.0 false nil
com.uber.nullaway:nullaway 0.14.4>0.15.0 false nil
net.sf.saxon:Saxon-HE@13.1 13.1>14.0 true nil
net.sf.saxon:Saxon-HE@12.10 12.10>12.11 false nil]]
for _, case in ipairs({ { "nil" }, { "userdata", io.stdout }, { "number", 7 } }) do
  local label, cutoff = case[1], case[2]
  local rows, asked, notes = run(cutoff)
  check("rows, cutoff " .. label, rows, NO_CUTOFF)
  check("no head, cutoff " .. label, asked, "  ")
  check("stale note, cutoff " .. label, count(notes, "rules_shell: entry can be removed from tools/mise-plugins/bazel-deps/lib/skips.lua"), 1)
end

local rows, asked, notes = run("2026-12-21T00:00:00.5Z")
check("rows, cutoff", rows, [[rules_java 9.9.0>9.10.0 false 2026-11-16T23:15:08Z
com.uber.nullaway:nullaway 0.14.4>0.14.5 false 2026-11-16T23:15:08Z
net.sf.saxon:Saxon-HE@12.10 12.10>12.11 false 2026-11-16T23:15:08Z]])
check("young rules_java", count(notes, "rules_java 9.11.0: published 2026-12-22T10:00:00Z, younger than the release age"), 1)
check("young Saxon 14.0", count(notes, "net.sf.saxon:Saxon-HE 14.0: published 2026-12-22T10:00:00Z, younger than the release age") > 0, true)
check("no date", count(notes, "com.uber.nullaway:nullaway 0.15.0: no release date, not offered"), 1)
check("BCR asked", asked:find(" https://bcr.bazel.build/modules/rules_java/9.10.0/source.json ", 1, true) ~= nil, true)
check("pom asked", asked:find(" " .. MAVEN .. "com/uber/nullaway/nullaway/0.14.5/nullaway-0.14.5.pom ", 1, true) ~= nil, true)
check("rules_shell not asked", asked:find("rules_shell", 1, true), nil)

-- nullaway two times at one version: one row, as for one pin.
check("one row for a pin named two times", run(nil, MODULE .. '\n  "com.uber.nullaway:nullaway:0.14.4",'), NO_CUTOFF)

print("plan_test: ok")
