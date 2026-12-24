-- SPDX-License-Identifier: MIT
-- Finds the versions that exist, as the Python planner that this plugin replaced did. It requires
-- no mise module: the hook gives the http module and the decoded JSON, and the tests give fakes.
local M = {}

local LOCK = "tools/build/maven_install.json"

-- A function that gets the body of a URL: nil for 404, an error for each other status but 200.
function M.fetcher(http)
  return function(url)
    local response = http.get({ url = url })
    if response.status_code == 200 then
      return response.body
    elseif response.status_code ~= 404 then
      error("GET " .. url .. " returned " .. tostring(response.status_code))
    end
  end
end

-- The repository URLs of the Maven lock, in the order of the file (the order of maven.install).
-- A Lua table has no key order, so the keys are read from the text.
function M.repositories(lock_text)
  local body = lock_text:match('"repositories"%s*:%s*(%b{})') or ""
  local found = {}
  for url in body:gmatch('"([^"]+)"%s*:%s*%[') do
    found[#found + 1] = url
  end
  return found
end

-- The versions of GROUP:ARTIFACT from the first repository that has its maven-metadata.xml.
function M.maven_versions(name, repositories, fetch)
  local group, artifact = name:match("^([^:]+):([^:]+)$")
  local path = group:gsub("%.", "/") .. "/" .. artifact .. "/maven-metadata.xml"
  for _, repository in ipairs(repositories) do
    local xml = fetch(repository:gsub("/+$", "") .. "/" .. path)
    if xml ~= nil then
      local found = {}
      local list = xml:match("<versioning>.-<versions>(.-)</versions>") or ""
      for version in list:gmatch("<version>%s*(.-)%s*</version>") do
        found[#found + 1] = version
      end
      return found
    end
  end
  io.stderr:write(name .. ": no repository of " .. LOCK .. " has it: no update is offered\n")
  return {}
end

-- The versions of a module of the Bazel Central Registry, less the yanked versions, from the
-- decoded https://bcr.bazel.build/modules/NAME/metadata.json.
function M.module_versions(metadata)
  local yanked = metadata.yanked_versions or {}
  local found = {}
  for _, version in ipairs(metadata.versions or {}) do
    if yanked[version] == nil then
      found[#found + 1] = version
    end
  end
  return found
end

-- The first capture of pattern in the body of url. No body or no match is an error that names
-- the source.
local function first(fetch, url, pattern, source)
  local text = fetch(url)
  if text == nil then
    error("No " .. source .. " at " .. url)
  end
  local match = text:match(pattern)
  if match == nil then
    error("No match for " .. pattern .. " in " .. source)
  end
  return match
end

-- The Error Prone version in the java_tools of a rules_java release. rules_java names the Bazel
-- commit that built its java_tools, and the MODULE.bazel of that commit pins error_prone_core.
function M.bundled_error_prone(rules_java, fetch)
  local raw = "https://raw.githubusercontent.com/bazelbuild/"
  local revision = first(fetch, raw .. "rules_java/" .. rules_java .. "/java/repositories.bzl",
    '"source_revision":%s*"(' .. string.rep("[0-9a-f]", 40) .. ')"', "rules_java")
  return first(fetch, raw .. "bazel/" .. revision .. "/MODULE.bazel",
    '"com%.google%.errorprone:error_prone_core:([0-9.]+)"', "Bazel")
end

-- The Error Prone version on which a release of error-prone-contrib is built.
function M.contrib_error_prone(version, fetch)
  local url = "https://repo.maven.apache.org/maven2/tech/picnic/error-prone-support/"
    .. ("error-prone-support/%s/error-prone-support-%s.pom"):format(version, version)
  return first(fetch, url, "<version%.error%-prone%-orig>([0-9.]+)</", "the pom of " .. version)
end

-- The Kotlin version that a release of the Spring Boot BOM manages.
function M.boot_kotlin(version, fetch)
  local url = "https://repo.maven.apache.org/maven2/org/springframework/boot/spring-boot-dependencies/"
    .. ("%s/spring-boot-dependencies-%s.pom"):format(version, version)
  return first(fetch, url, "<kotlin%.version>([^<]+)</", "the pom of Spring Boot " .. version)
end

return M
