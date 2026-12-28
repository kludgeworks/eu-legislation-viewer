-- SPDX-License-Identifier: MIT
local apply = require("apply")

local function check(name, actual, expected)
  if actual ~= expected then
    io.stderr:write(name .. ": expected " .. tostring(expected) .. ", got " .. tostring(actual) .. "\n")
    os.exit(1)
  end
end

local module = 'bazel_dep(name = "rules_java", version = "9.9.0")\n"com.uber.nullaway:nullaway:0.14.4",\n'

-- fail: true fails each run; a string fails each run whose MODULE.bazel has it.
-- copied: the number of lock files that a failing run copies back before it fails.
local function fakes(fail, copied)
  local f = { files = { ["MODULE.bazel"] = module }, runs = {}, warnings = {} }
  for _, lock in ipairs(apply.LOCKS) do
    f.files[lock] = "locks of the original"
  end
  f.effects = {
    read = function(path)
      return f.files[path]
    end,
    write = function(path, text)
      f.files[path] = text
    end,
    run = function(script, root, work, locks)
      local text = f.files["MODULE.bazel"]
      f.runs[#f.runs + 1] = { script, root, work, text, locks }
      local failing = fail == true or (fail and text:find(fail, 1, true))
      for i, lock in ipairs(locks) do
        if failing and i > (copied or 0) then
          break
        end
        f.files[lock] = "locks of " .. text
      end
      if fail == true then
        error("bazel failed", 0)
      elseif failing then
        error("repin: pinning Maven\nERROR: no compatibility_proxy\nFAILED: ", 0)
      end
    end,
    warn = function(line)
      f.warnings[#f.warnings + 1] = line
    end,
    root = function()
      return "/project"
    end,
    cwd = function()
      return "/tmp/work"
    end,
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
check("run locks", f.runs[1][5], apply.LOCKS)

f = fakes(true)
ok, message = apply.apply({ changes = { change } }, f.effects)
check("failing run fails", ok, false)
check("failing run message", message, "com.uber.nullaway:nullaway 0.14.4 -> 0.13.1: bazel failed\nbazel failed")

local breaking = { path = "MODULE.bazel", name = "rules_java", from = "9.9.0", to = "10.0.0" }
f = fakes("10.0.0")
ok, message = apply.apply({ changes = { breaking, change } }, f.effects)
check("a failing module is skipped", ok, true)
check("the others go out", f.files["MODULE.bazel"], (module:gsub("0%.14%.4", "0.13.1")))
check("all, then one at a time", #f.runs, 3)
check("the skip is reported", f.warnings[1], "skipped rules_java 9.9.0 -> 10.0.0: ERROR: no compatibility_proxy")
check("one report", #f.warnings, 1)

f = fakes("10.0.0")
ok, message = apply.apply({ changes = { change, breaking } }, f.effects)
check("a failing last module is skipped", ok, true)
check("the last repin that passed is kept", f.files["MODULE.bazel"], (module:gsub("0%.14%.4", "0.13.1")))

local pinned = module:gsub("0%.14%.4", "0.13.1")
f = fakes("10.0.0", 1)
ok, message = apply.apply({ changes = { change, breaking } }, f.effects)
check("a partial copy is skipped", ok, true)
for _, lock in ipairs(apply.LOCKS) do
  check("a partial copy restores " .. lock, f.files[lock], "locks of " .. pinned)
end

f = fakes(true, 1)
ok, message = apply.apply({ changes = { breaking, change } }, f.effects)
check("nothing pinned fails", ok, false)
for _, lock in ipairs(apply.LOCKS) do
  check("nothing pinned restores " .. lock, f.files[lock], "locks of the original")
end
check(
  "nothing pinned message",
  message,
  "no module could be pinned:\nrules_java 9.9.0 -> 10.0.0: bazel failed\ncom.uber.nullaway:nullaway 0.14.4 -> 0.13.1: bazel failed"
)
check("nothing pinned leaves MODULE.bazel", f.files["MODULE.bazel"], module)

f = fakes(false)
ok, message = apply.apply({ changes = { { name = "rules_java", from = "9.8.0", to = "9.10.0" } } }, f.effects)
check("stale pin fails", ok, false)
check("stale pin message", message, "stale pin: rules_java")
check("stale pin runs nothing", #f.runs, 0)
check("stale pin writes nothing", f.files["MODULE.bazel"], module)

f = fakes(false)
f.effects.root = function()
  return nil
end
check("no root fails", apply.apply({ changes = { change } }, f.effects), false)
check("no root runs nothing", #f.runs, 0)

local commands = {}
package.loaded.cmd = {
  exec = function(command)
    commands[#commands + 1] = command
    return "/tmp/work\n"
  end,
}
f = fakes(false)
f.effects.run, f.effects.cwd = nil, nil
check("default run succeeds", apply.apply({ changes = { change } }, f.effects), true)
check(
  "default run command",
  commands[2],
  (
    "bash '/plugins/bazel-deps/bin/repin.bash' '/project' '/tmp/work' 'MODULE.bazel.lock'"
    .. " 'tools/build/maven_install.json' 'tools/build/pmd_maven_install.json' >&2"
  )
)

print("apply_test: ok")
