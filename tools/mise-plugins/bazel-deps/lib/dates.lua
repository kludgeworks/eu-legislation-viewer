-- SPDX-License-Identifier: MIT
-- Finds when a version was published, so that the plan can honour the release age of mise. It
-- requires no mise module: the hook gives the http module, and the tests give fakes.
local M = {}
local MONTHS = { Jan = 1, Feb = 2, Mar = 3, Apr = 4, May = 5, Jun = 6, Jul = 7, Aug = 8, Sep = 9, Oct = 10, Nov = 11, Dec = 12 }

-- A function that gets the headers of a URL: nil for 404, an error for each other status but 200.
function M.header_fetcher(http)
  return function(url)
    local response = http.head({ url = url })
    if response.status_code == 200 then
      return response.headers
    elseif response.status_code ~= 404 then
      error("HEAD " .. url .. " returned " .. tostring(response.status_code))
    end
  end
end

-- The UTC time in RFC 3339 of an HTTP date, such as "Mon, 16 Nov 2026 23:15:08 GMT". Nil for other text.
function M.rfc3339(http_date)
  local day, month, year, time = tostring(http_date):match("^%a%a%a, (%d%d?) (%a%a%a) (%d%d%d%d) (%d%d:%d%d:%d%d) GMT$")
  if MONTHS[month] ~= nil then
    return ("%s-%02d-%02dT%sZ"):format(year, MONTHS[month], tonumber(day), time)
  end
end

-- The date of the first repository, in order, that has the .pom of GROUP:ARTIFACT at version.
function M.maven(name, version, repositories, head)
  local group, artifact = name:match("^([^:]+):([^:]+)$")
  local path = ("%s/%s/%s/%s-%s.pom"):format(group:gsub("%.", "/"), artifact, version, artifact, version)
  for _, repository in ipairs(repositories) do
    local headers = head(repository:gsub("/+$", "") .. "/" .. path)
    if headers ~= nil then
      return M.rfc3339(headers["last-modified"])
    end
  end
end

-- The date of the source.json of a module version in the Bazel Central Registry.
function M.module(name, version, head)
  local headers = head(("https://bcr.bazel.build/modules/%s/%s/source.json"):format(name, version))
  return headers and M.rfc3339(headers["last-modified"])
end

-- The cutoff of mise, or nil when mise gives none (JSON null comes as a light userdata).
function M.cutoff(ctx)
  return type(ctx.cutoff) == "string" and ctx.cutoff or nil
end

-- True when the date is not after the cutoff. Both are UTC in RFC 3339, so the text compares.
function M.eligible(date, cutoff)
  return date:sub(1, 19) <= cutoff:sub(1, 19)
end

return M
