-- SPDX-License-Identifier: MIT
local registry = require("registry")

local function check(name, actual, expected)
  if actual ~= expected then
    io.stderr:write(name .. ": expected " .. tostring(expected) .. ", got " .. tostring(actual) .. "\n")
    os.exit(1)
  end
end

local function read(file)
  return assert(io.open("tools/mise-plugins/bazel-deps/test/testdata/" .. file, "rb")):read("*a")
end

-- Checks that f fails with a message that holds text.
local function fails(name, f, text)
  local ok, message = pcall(f)
  check(name, not ok and tostring(message):find(text, 1, true) ~= nil, true)
end

-- A fetch that answers each URL from a map (nil = 404) and records the URLs in order.
local function fake_fetch(answers)
  local asked = {}
  return function(url)
    asked[#asked + 1] = url
    return answers[url]
  end, asked
end

-- The result of f and the text that f writes to stderr.
local function stderr_of(f)
  local real, lines = io.stderr, {}
  io.stderr = {
    write = function(_, text)
      lines[#lines + 1] = text
    end,
  }
  local result = f()
  io.stderr = real
  return result, table.concat(lines)
end

-- fetcher: the fake http answers with the status at the end of the URL.
local fetch = registry.fetcher({
  get = function(request)
    local status = tonumber(request.url:match("(%d+)$"))
    return { status_code = status, body = "body " .. status }
  end,
})
check("fetcher 200", fetch("https://x.example/200"), "body 200")
check("fetcher 404", fetch("https://x.example/404"), nil)
fails("fetcher 500", function()
  fetch("https://x.example/500")
end, "GET https://x.example/500 returned 500")

-- repositories: the order of the file, not the number that the hash keeps under the same key.
local repositories = registry.repositories(read("maven_install.json"))
local expected = {
  "https://repo1.maven.org/maven2/",
  "https://packages.jetbrains.team/maven/p/cmp/dev/",
  "https://dl.google.com/dl/android/maven2/",
}
check("repositories", table.concat(repositories, " "), table.concat(expected, " "))
check("repositories none", #registry.repositories("{}"), 0)

-- maven_versions: a 404 goes to the next repository, and the first that answers wins.
local PATH = "androidx/compose/runtime/runtime-desktop/maven-metadata.xml"
local NAME = "androidx.compose.runtime:runtime-desktop"
local fetch_two, asked = fake_fetch({
  [expected[2] .. PATH] = read("maven-metadata.xml"),
  [expected[3] .. PATH] = "<versioning><versions><version>9.9.9</version></versions></versioning>",
})
local found, stderr = stderr_of(function()
  return registry.maven_versions(NAME, repositories, fetch_two)
end)
check("maven asked", table.concat(asked, " "), expected[1] .. PATH .. " " .. expected[2] .. PATH)
check("maven count", #found, 90)
check("maven ends", found[1] .. " " .. found[#found], "1.6.0-alpha07 1.14.0-alpha03")
check("maven stderr", stderr, "")
local none, line = stderr_of(function()
  return registry.maven_versions(NAME, repositories, fake_fetch({}))
end)
check("maven none", #none, 0)
check(
  "maven none line",
  line,
  NAME .. ": no repository of tools/build/maven_install.json has it: no update is offered\n"
)

-- module_versions
local modules =
  registry.module_versions({ versions = { "1.0.0", "1.1.0", "1.2.0" }, yanked_versions = { ["1.1.0"] = "broken" } })
check("modules", table.concat(modules, " "), "1.0.0 1.2.0")
check("modules no yanked", table.concat(registry.module_versions({ versions = { "2.0" } }), " "), "2.0")

-- bundled_error_prone
local REVISION = string.rep("ab", 20)
local RULES = "https://raw.githubusercontent.com/bazelbuild/rules_java/8.9.0/java/repositories.bzl"
local BAZEL = "https://raw.githubusercontent.com/bazelbuild/bazel/" .. REVISION .. "/MODULE.bazel"
check(
  "bundled",
  registry.bundled_error_prone(
    "8.9.0",
    fake_fetch({
      [RULES] = '    "java_tools": {\n        "source_revision": "' .. REVISION .. '",\n',
      [BAZEL] = 'maven.install(artifacts = [\n    "com.google.errorprone:error_prone_core:2.41.0",\n',
    })
  ),
  "2.41.0"
)
fails("bundled no revision", function()
  registry.bundled_error_prone("8.9.0", fake_fetch({ [RULES] = '"source_revision": "abc"' }))
end, "in rules_java")
fails("bundled no pin", function()
  registry.bundled_error_prone(
    "8.9.0",
    fake_fetch({ [RULES] = '"source_revision": "' .. REVISION .. '"', [BAZEL] = "" })
  )
end, "in Bazel")

-- contrib_error_prone
local POM = "https://repo.maven.apache.org/maven2/tech/picnic/error-prone-support/"
  .. "error-prone-support/0.27.0/error-prone-support-0.27.0.pom"
check(
  "contrib",
  registry.contrib_error_prone(
    "0.27.0",
    fake_fetch({
      [POM] = "<properties>\n  <version.error-prone-orig>2.42.0</version.error-prone-orig>\n",
    })
  ),
  "2.42.0"
)
fails("contrib no match", function()
  registry.contrib_error_prone("0.27.0", fake_fetch({ [POM] = "<project/>" }))
end, "in the pom of 0.27.0")

print("registry_test: ok")
