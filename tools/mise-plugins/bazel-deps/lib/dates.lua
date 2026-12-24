-- SPDX-License-Identifier: MIT
-- Maven metadata and the Bazel registry give no release date, so the date is the Last-Modified header.
local M = {}
local MONTHS =
  { Jan = 1, Feb = 2, Mar = 3, Apr = 4, May = 5, Jun = 6, Jul = 7, Aug = 8, Sep = 9, Oct = 10, Nov = 11, Dec = 12 }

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

function M.rfc3339(http_date)
  local day, month, year, time = tostring(http_date):match("^%a%a%a, (%d%d?) (%a%a%a) (%d%d%d%d) (%d%d:%d%d:%d%d) GMT$")
  if MONTHS[month] ~= nil then
    return ("%s-%02d-%02dT%sZ"):format(year, MONTHS[month], tonumber(day), time)
  end
end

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

function M.module(name, version, head)
  local headers = head(("https://bcr.bazel.build/modules/%s/%s/source.json"):format(name, version))
  return headers and M.rfc3339(headers["last-modified"])
end

-- mise gives JSON null as a light userdata.
function M.cutoff(ctx)
  return type(ctx.cutoff) == "string" and ctx.cutoff or nil
end

-- Both dates are UTC in RFC 3339, so the text compares to the second.
function M.eligible(date, cutoff)
  return date:sub(1, 19) <= cutoff:sub(1, 19)
end

return M
