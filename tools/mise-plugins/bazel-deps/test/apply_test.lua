-- SPDX-License-Identifier: MIT
local apply = require("apply")

local function check(name, actual, expected)
  if actual ~= expected then
    io.stderr:write(name .. ": expected " .. tostring(expected) .. ", got " .. tostring(actual) .. "\n")
    os.exit(1)
  end
end

local module = 'bazel_dep(name = "rules_java", version = "9.9.0")\n"com.uber.nullaway:nullaway:0.14.4",\n'

-- Fakes of the effects. files is the fake working directory.
local function fakes(fail)
  local f = { files = { ["MODULE.bazel"] = module }, runs = {} }
  f.effects = {
    read = function(path) return f.files[path] end,
    write = function(path, text) f.files[path] = text end,
    run = function(script, root, work)
      f.runs[#f.runs + 1] = { script, root, work }
      if fail then error("bazel failed", 0) end
    end,
    root = function() return "/project" end,
    cwd = function() return "/tmp/work" end,
    plugin = "/plugins/bazel-deps",
  }
  return f
end

local change = { path = "MODULE.bazel", name = "com.uber.nullaway:nullaway", from = "0.14.4", to = "0.13.1" }

local f = fakes(false)
local ok, message = apply.apply({ changes = { change } }, f.effects)
check("apply succeeds", ok, true)
check("no message", message, nil)
check("rewrite reaches write", f.files["MODULE.bazel"], (module:gsub("0%.14%.4", "0.13.1")))
check("one run", #f.runs, 1)
check("run script", f.runs[1][1], "/plugins/bazel-deps/bin/repin.bash")
check("run root", f.runs[1][2], "/project")
check("run work", f.runs[1][3], "/tmp/work")

f = fakes(true)
ok, message = apply.apply({ changes = { change } }, f.effects)
check("failing run fails", ok, false)
check("failing run message", message, "bazel failed")

f = fakes(false)
ok, message = apply.apply({ changes = { { name = "rules_java", from = "9.8.0", to = "9.10.0" } } }, f.effects)
check("stale pin fails", ok, false)
check("stale pin message", message, "stale pin: rules_java")
check("stale pin runs nothing", #f.runs, 0)
check("stale pin writes nothing", f.files["MODULE.bazel"], module)

f = fakes(false)
f.effects.root = function() return nil end
check("no root fails", apply.apply({ changes = { change } }, f.effects), false)
check("no root runs nothing", #f.runs, 0)

-- The default run starts repin.bash without the tokens of the GitHub App.
local commands = {}
package.loaded.cmd = { exec = function(command) commands[#commands + 1] = command return "/tmp/work\n" end }
f = fakes(false)
f.effects.run, f.effects.cwd = nil, nil
check("default run succeeds", apply.apply({ changes = { change } }, f.effects), true)
check("default run command", commands[2],
  "env -u GITHUB_TOKEN -u GH_TOKEN bash '/plugins/bazel-deps/bin/repin.bash' '/project' '/tmp/work' >&2")

print("apply_test: ok")
