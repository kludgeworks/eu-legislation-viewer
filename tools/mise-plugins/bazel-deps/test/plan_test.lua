-- SPDX-License-Identifier: MIT
local plan = require("plan")
local function check(name, actual, expected)
  assert(actual == expected, name .. ": expected " .. tostring(expected) .. ", got " .. tostring(actual))
end
local MAVEN = "https://repo1.maven.org/maven2/"
local MODULE = [[bazel_dep(name = "rules_java", version = "9.9.0")
bazel_dep(name = "rules_shell", version = "0.10.0")
bazel_dep(name = "rules_kotlin", version = "2.4.10")
  "org.springframework.boot:spring-boot-dependencies:4.2.0",
  "com.uber.nullaway:nullaway:0.14.4",
  "net.sf.saxon:Saxon-HE:13.1",
  "net.sf.saxon:Saxon-HE:12.10",]]
local function metadata(list)
  return "<versioning><versions><version>" .. table.concat(list, "</version><version>") .. "</version></versions>"
end
local BODIES = {
  ["https://bcr.bazel.build/modules/rules_java/metadata.json"] = { versions = { "9.9.0", "9.10.0", "9.11.0" } },
  ["https://bcr.bazel.build/modules/rules_shell/metadata.json"] = { versions = { "0.9.0", "0.10.0" } },
  ["https://bcr.bazel.build/modules/rules_kotlin/metadata.json"] = { versions = { "2.4.10", "2.4.21", "2.5.0" } },
  [MAVEN .. "org/springframework/boot/spring-boot-dependencies/maven-metadata.xml"] = metadata({ "4.2.0", "4.2.1" }),
  ["https://repo.maven.apache.org/maven2/org/springframework/boot/spring-boot-dependencies/4.2.1/spring-boot-dependencies-4.2.1.pom"] = assert(
    io.open("tools/mise-plugins/bazel-deps/test/testdata/spring-boot-dependencies-4.2.1.pom")
  ):read("*a"),
  [MAVEN .. "com/uber/nullaway/nullaway/maven-metadata.xml"] = metadata({ "0.14.4", "0.14.5", "0.15.0" }),
  [MAVEN .. "net/sf/saxon/Saxon-HE/maven-metadata.xml"] = metadata({ "12.10", "12.11", "13.1", "14.0" }),
  [MAVEN .. "org/jetbrains/kotlin/kotlin-compose-compiler-plugin-embeddable/maven-metadata.xml"] = metadata({
    "2.4.10",
    "2.4.21",
  }),
}
local LOCK = '{"artifacts": {"org.jetbrains.kotlin:kotlin-stdlib": {"version": "2.4.10"}}, "repositories": {"'
  .. MAVEN
  .. '": ["x"]}}'
local lock = LOCK
local OLD, YOUNG = "Mon, 16 Nov 2026 23:15:08 GMT", "Tue, 22 Dec 2026 10:00:00 GMT"
local DATES = {
  ["https://bcr.bazel.build/modules/rules_java/9.10.0/source.json"] = OLD,
  ["https://bcr.bazel.build/modules/rules_java/9.11.0/source.json"] = YOUNG,
  [MAVEN .. "com/uber/nullaway/nullaway/0.14.5/nullaway-0.14.5.pom"] = OLD,
  ["https://bcr.bazel.build/modules/rules_kotlin/2.4.21/source.json"] = OLD,
  [MAVEN .. "org/springframework/boot/spring-boot-dependencies/4.2.1/spring-boot-dependencies-4.2.1.pom"] = YOUNG,
  [MAVEN .. "net/sf/saxon/Saxon-HE/12.11/Saxon-HE-12.11.pom"] = OLD,
  [MAVEN .. "net/sf/saxon/Saxon-HE/14.0/Saxon-HE-14.0.pom"] = YOUNG,
}

local function run(cutoff, module, dates, skips)
  local asked, notes = {}, {}
  local rows = plan.plan({ cutoff = cutoff }, {
    read = function(path)
      return path == "MODULE.bazel" and (module or MODULE) or lock
    end,
    fetch = function(url)
      return BODIES[url]
    end,
    head = function(url)
      table.insert(asked, url)
      local date = (dates or {})[url] or DATES[url]
      return date and { ["last-modified"] = date }
    end,
    decode = function(body)
      return body
    end,
    warn = function(line)
      notes[#notes + 1] = line
    end,
    skips = function()
      return { { artifact = "rules_shell", versions = { "0.9.0" }, reason = "old" }, skips }
    end,
  })
  local lines = {}
  for _, r in ipairs(rows) do
    lines[#lines + 1] = ("%s %s>%s %s %s"):format(r.name, r.from, r.to, tostring(r.breaking), tostring(r.published_at))
      .. (r.path == "MODULE.bazel" and "" or " in " .. r.path)
  end
  return table.concat(lines, "\n"), " " .. table.concat(asked, " ") .. " ", table.concat(notes, "\n")
end

local function count(text, line)
  local n = 0
  for each in text:gmatch("[^\n]+") do
    n = n + (each == line and 1 or 0)
  end
  return n
end

-- The fixture POM of Boot 4.2.1 manages Kotlin 2.4.21.
local NO_CUTOFF = [[rules_java 9.9.0>9.11.0 false nil
rules_kotlin 2.4.10>2.4.21 false nil
org.springframework.boot:spring-boot-dependencies 4.2.0>4.2.1 false nil
com.uber.nullaway:nullaway 0.14.4>0.15.0 false nil
net.sf.saxon:Saxon-HE@13.1 13.1>14.0 true nil
net.sf.saxon:Saxon-HE@12.10 12.10>12.11 false nil]]
for _, case in ipairs({ { "nil" }, { "userdata", io.stdout }, { "number", 7 } }) do
  local label, cutoff = case[1], case[2]
  local rows, asked, notes = run(cutoff)
  check("rows, cutoff " .. label, rows, NO_CUTOFF)
  check("no head, cutoff " .. label, asked, "  ")
  check(
    "stale note, cutoff " .. label,
    count(notes, "rules_shell: entry can be removed from .config/dependency-skips.pkl"),
    1
  )
end

local rows, asked, notes = run("2026-12-21T00:00:00.5Z")
check(
  "rows, cutoff",
  rows,
  [[rules_java 9.9.0>9.10.0 false 2026-11-16T23:15:08Z
com.uber.nullaway:nullaway 0.14.4>0.14.5 false 2026-11-16T23:15:08Z
net.sf.saxon:Saxon-HE@12.10 12.10>12.11 false 2026-11-16T23:15:08Z]]
)
check(
  "young rules_java",
  count(notes, "rules_java 9.11.0: published 2026-12-22T10:00:00Z, younger than the release age"),
  1
)
check(
  "young Saxon 14.0",
  count(notes, "net.sf.saxon:Saxon-HE 14.0: published 2026-12-22T10:00:00Z, younger than the release age") > 0,
  true
)
check("Boot young: Kotlin of the lock", count(notes, "rules_kotlin@2.4.21: Spring Boot manages Kotlin 2.4.10"), 1)
lock = '{"version": "4", "artifacts": [["org.jetbrains.kotlin:kotlin-stdlib:2.4.10", "00", 1]], "repositories": {"'
  .. MAVEN
  .. '": ["x"]}}'
_, _, notes = run("2026-12-21T00:00:00.5Z")
check("Kotlin of a lock of version 4", count(notes, "rules_kotlin@2.4.21: Spring Boot manages Kotlin 2.4.10"), 1)
lock = LOCK
check("no date", count(notes, "com.uber.nullaway:nullaway 0.15.0: no release date, not offered"), 1)
check("BCR asked", asked:find(" https://bcr.bazel.build/modules/rules_java/9.10.0/source.json ", 1, true) ~= nil, true)
check(
  "pom asked",
  asked:find(" " .. MAVEN .. "com/uber/nullaway/nullaway/0.14.5/nullaway-0.14.5.pom ", 1, true) ~= nil,
  true
)
check("rules_shell not asked", asked:find("rules_shell", 1, true), nil)

-- Boot 4.2.1 moves Kotlin only when both Kotlin pins can move to 2.4.21.
local COMPOSE = "org.jetbrains.kotlin:kotlin-compose-compiler-plugin-embeddable"
local KOTLIN_MODULE = MODULE .. '\n  "' .. COMPOSE .. ':2.4.10",'
local BOOT_POM = MAVEN .. "org/springframework/boot/spring-boot-dependencies/4.2.1/spring-boot-dependencies-4.2.1.pom"
local COMPOSE_POM = MAVEN
  .. "org/jetbrains/kotlin/kotlin-compose-compiler-plugin-embeddable/2.4.21/kotlin-compose-compiler-plugin-embeddable-2.4.21.pom"
local CUTOFF = "2026-12-21T00:00:00.5Z"
rows = run(CUTOFF, KOTLIN_MODULE, { [BOOT_POM] = OLD, [COMPOSE_POM] = OLD })
for _, line in ipairs({
  "rules_kotlin 2.4.10>2.4.21 false 2026-11-16T23:15:08Z",
  "org.springframework.boot:spring-boot-dependencies 4.2.0>4.2.1 false 2026-11-16T23:15:08Z",
  COMPOSE .. " 2.4.10>2.4.21 false 2026-11-16T23:15:08Z",
}) do
  check("both eligible: " .. line, count(rows, line), 1)
end
local function held(label, companion, compose_date, skip)
  local found, _, said = run(CUTOFF, KOTLIN_MODULE, { [BOOT_POM] = OLD, [COMPOSE_POM] = compose_date }, skip)
  check(label .. ": no Kotlin rows", found:find("kotlin", 1, true) or found:find("spring-boot", 1, true), nil)
  local note = "org.springframework.boot:spring-boot-dependencies@4.2.1: "
    .. companion
    .. " cannot move to Kotlin 2.4.21"
  check(label .. ": note", count(said, note), 1)
end
held("companion too young", COMPOSE, YOUNG)
held(
  "companion skipped",
  "rules_kotlin",
  OLD,
  { artifact = "rules_kotlin", versions = { "2.4.21" }, reason = "broken" }
)

check("one row for a pin named two times", run(nil, MODULE .. '\n  "com.uber.nullaway:nullaway:0.14.4",'), NO_CUTOFF)

print("plan_test: ok")
