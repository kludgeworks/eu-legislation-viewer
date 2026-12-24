-- SPDX-License-Identifier: MIT
-- Runs a hook as mise does, with stubs of the vfox modules: http serves the files below HTTP_DIR
-- (no file is a 404), and json decodes through jq. Usage: luajit hooks.lua PLUGIN plan|apply.
-- plan writes one change a line ("NAME FROM TO BREAKING"); apply reads those lines.
local plugin, hook = arg[1], arg[2]
package.path = plugin .. "/lib/?.lua;" .. package.path

local function exec(command)
  local out = os.tmpname()
  local status = os.execute(command .. " >" .. out)
  local file = assert(io.open(out))
  local text = file:read("*a")
  file:close()
  os.remove(out)
  if status ~= 0 and status ~= true then
    error("Command failed: " .. command, 0)
  end
  return text
end

local function serve(request)
  local file = io.open(os.getenv("HTTP_DIR") .. "/" .. request.url:gsub("^https://", ""), "rb")
  return file and { status_code = 200, body = file:read("*a"), headers = {} } or { status_code = 404 }
end

local LUA =
  [[def lua: if type == "object" then "{" + (to_entries | map("[" + (.key | tojson) + "]=" + (.value | lua)) | join(",")) + "}"
  elif type == "array" then "{" + (map(lua) | join(",")) + "}" elif type == "null" then "nil" else tojson end; lua]]
local function decode(text)
  local path = os.tmpname()
  local file = assert(io.open(path, "w"))
  file:write(text)
  file:close()
  local lua = exec("jq -r '" .. LUA .. "' " .. path)
  os.remove(path)
  return assert(loadstring("return " .. lua))()
end

package.preload.http = function()
  return { get = serve, head = serve }
end
package.preload.json = function()
  return { decode = decode }
end
package.preload.cmd = function()
  return { exec = exec }
end
package.preload.log = function()
  return {
    warn = function(line)
      io.stderr:write(line, "\n")
    end,
  }
end
RUNTIME = { pluginDirPath = plugin }
for _, file in ipairs({ "metadata", "hooks/deps_upgrade_plan", "hooks/deps_upgrade_apply" }) do
  dofile(plugin .. "/" .. file .. ".lua")
end

if hook == "plan" then
  for _, c in ipairs(PLUGIN:DepsUpgradePlan({})) do
    print(table.concat({ c.name, c.from, c.to, tostring(c.breaking) }, " "))
  end
else
  local changes = {}
  for line in io.stdin:lines() do
    local name, from, to = line:match("^(%S+) (%S+) (%S+)")
    changes[#changes + 1] = { path = "MODULE.bazel", name = name, from = from, to = to }
  end
  local ok, message = PLUGIN:DepsUpgradeApply({ changes = changes })
  if not ok then
    io.stderr:write(message, "\n")
    os.exit(1)
  end
end
