-- SPDX-License-Identifier: MIT
local pins = require("pins")

local function check(name, actual, expected)
  if actual ~= expected then
    io.stderr:write(name .. ": expected " .. tostring(expected) .. ", got " .. tostring(actual) .. "\n")
    os.exit(1)
  end
end

local file = assert(io.open("tools/mise-plugins/bazel-deps/test/testdata/MODULE.bazel", "rb"))
local text = file:read("*a")
file:close()

-- One line for each pin: kind, plan name and version.
local function listed(source)
  local read = pins.read(source)
  local names = pins.names(read)
  local lines = {}
  for i, pin in ipairs(read) do
    lines[i] = pin.kind .. " " .. names[i] .. " " .. pin.version
  end
  return table.concat(lines, "\n")
end

local contrib = "tech.picnic.error-prone-support:error-prone-contrib"
local refaster = "tech.picnic.error-prone-support:refaster-runner"

check(
  "read and names",
  listed(text),
  table.concat({
    "module rules_java 9.9.0",
    "module rules_jvm_external 7.2",
    "module luajit 2.1.1794214635",
    "maven net.sf.saxon:Saxon-HE@13.1 13.1",
    "maven io.xspec:xspec 4.1.2",
    "maven " .. contrib .. " 0.30.0",
    "maven " .. refaster .. " 0.30.0",
    "maven org.springframework.boot:spring-boot-loader-tools 4.2.1",
    "maven com.github.luben:zstd-jni 1.5.7-4",
    "maven io.soabase.record-builder:record-builder-core 53",
    "maven net.sourceforge.pmd:pmd-dist 7.30.0",
    "maven net.sf.saxon:Saxon-HE@12.10 12.10",
  }, "\n")
)
check("read name without the version", pins.read(text)[4].name, "net.sf.saxon:Saxon-HE")
check("one version pinned two times", listed('"a:b:1"\n  "a:b:1"\n'), "maven a:b 1\nmaven a:b 1")

-- The text with one literal string replaced, which must be there one time.
local function replaced(source, old, new)
  local first, last = source:find(old, 1, true)
  assert(first and not source:find(old, last + 1, true), old)
  return source:sub(1, first - 1) .. new .. source:sub(last + 1)
end

local function rewrite(changes)
  return pins.rewrite(text, changes)
end

check("no change", rewrite({}), text)
check(
  "Saxon 12 only",
  rewrite({ { name = "net.sf.saxon:Saxon-HE@12.10", from = "12.10", to = "12.11" } }),
  replaced(text, "Saxon-HE:12.10", "Saxon-HE:12.11")
)

local expected = replaced(text, '"7.2"', '"7.10.1"')
expected = replaced(expected, "contrib:0.30.0", "contrib:0.31.0")
expected = replaced(expected, "runner:0.30.0", "runner:0.31.0")
expected = replaced(expected, "tools:4.2.1", "tools:4.3.0")
expected = replaced(expected, "1.5.7-4", "1.5.7-10")
check(
  "several changes",
  rewrite({
    { name = "com.github.luben:zstd-jni", from = "1.5.7-4", to = "1.5.7-10" },
    { name = "rules_jvm_external", from = "7.2", to = "7.10.1" },
    { name = contrib, from = "0.30.0", to = "0.31.0" },
    { name = refaster, from = "0.30.0", to = "0.31.0" },
    { name = "org.springframework.boot:spring-boot-loader-tools", from = "4.2.1", to = "4.3.0" },
  }),
  expected
)
check(
  "two pins of one name",
  pins.rewrite('"a:b:1"\n"a:b:1"', { { name = "a:b", from = "1", to = "2" } }),
  '"a:b:2"\n"a:b:2"'
)

local function stale(name, change)
  local ok, message = pcall(rewrite, { change })
  check(name .. " fails", ok, false)
  check(name .. " message", message, "stale pin: " .. change.name)
end

stale("stale version", { name = "rules_java", from = "9.8.0", to = "9.10.0" })
stale("plain name of two versions", { name = "net.sf.saxon:Saxon-HE", from = "13.1", to = "13.2" })
stale("coordinate in a comment", { name = "com.example:in-a-comment", from = "1.0.0", to = "2.0.0" })

print("pins_test: ok")
