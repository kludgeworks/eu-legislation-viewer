-- SPDX-License-Identifier: MIT
local types_node = require("types_node")
local function check(name, actual, expected)
  assert(actual == expected, name .. ": expected " .. tostring(expected) .. ", got " .. tostring(actual))
end

local function toml(node)
  return ('[env]\nnode = "99"\n\n[tools]\nprettier = "3.10.3"\nnode = "%s" # the major\n'):format(node)
end
local function package(pin)
  return ('{\n  "devDependencies": {\n    "@types/node": "%s",\n    "typescript": "6.0.3"\n  }\n}\n'):format(pin)
end
local PACKUMENT = [[{"name": "@types/node", "versions": {"24.19.5": {"time": "nested"}},
"time": {"created": "2016-05-17T18:20:51.000Z", "modified": "2026-12-20T00:00:00.000Z",
"24.9.10": "2026-10-01T10:00:00.000Z", "24.19.4": "2026-11-20T10:00:00.000Z",
"24.19.5": "2026-12-10T11:36:44.796Z", "24.20.0-beta.1": "2026-12-11T00:00:00.000Z",
"26.6.11": "2026-11-26T09:00:00.000Z", "26.6.12": "2026-12-19T09:00:00.000Z"},
"dist-tags": {"latest": "26.6.12"}}]]

local function plan(node, pin, ctx)
  local asked = {}
  local rows = types_node.plan(ctx or {}, {
    read = function(path)
      return path == "mise.toml" and toml(node) or package(pin)
    end,
    fetch = function(url)
      asked[#asked + 1] = url
      return PACKUMENT
    end,
  })
  local lines = {}
  for _, r in ipairs(rows) do
    lines[#lines + 1] = ("%s %s %s>%s %s %s"):format(r.path, r.name, r.from, r.to, tostring(r.breaking), r.published_at)
  end
  return table.concat(lines, "\n"), table.concat(asked, " ")
end

local rows, asked = plan("24", "24.19.4")
check(
  "newest of the major of node",
  rows,
  "viewer/package.json @types/node 24.19.4>24.19.5 false 2026-12-10T11:36:44.796Z"
)
check("registry", asked, "https://registry.npmjs.org/@types/node")
check(
  "cutoff",
  plan("24", "24.9.10", { cutoff = "2026-12-01T00:00:00Z" }),
  "viewer/package.json @types/node 24.9.10>24.19.4 false 2026-11-20T10:00:00.000Z"
)
check("cutoff not a string", plan("24", "24.19.4", { cutoff = io.stdout }), rows)
check("current", plan("24", "24.19.5"), "")
check("no version before the cutoff", plan("24", "24.19.5", { cutoff = "2020-01-01T00:00:00Z" }), "")
check(
  "new major of node",
  plan("26", "24.19.5"),
  "viewer/package.json @types/node 24.19.5>26.6.12 false 2026-12-19T09:00:00.000Z"
)
check(
  "pin above the major of node",
  plan("24", "26.6.12"),
  "viewer/package.json @types/node 26.6.12>24.19.5 false 2026-12-10T11:36:44.796Z"
)
check("range", plan("24", "^24.0.0"), "viewer/package.json @types/node ^24.0.0>24.19.5 false 2026-12-10T11:36:44.796Z")
local other, none = plan("24", "24.19.4", { packages = { "typescript" } })
check("other package", other, "")
check("other package, no fetch", none, "")
check("asked by name", plan("24", "24.19.4", { packages = { "@types/node" } }), rows)
check("major from [tools] only", types_node.node_major(toml("24")), 24)
check("no node", pcall(types_node.node_major, '[tools]\njava = "25"\n'), false)

local written, commands = {}, {}
local ok = types_node.apply(
  { changes = { { path = "viewer/package.json", name = "@types/node", from = "24.19.4", to = "24.19.5" } } },
  {
    read = function()
      return package("24.19.4")
    end,
    write = function(path, text)
      written[path] = text
    end,
    exec = function(command)
      commands[#commands + 1] = command
      return command == "pwd -P" and "/tmp/copy\n" or "/opt/aube/bin/aube\n"
    end,
    root = function()
      return "/home/it's"
    end,
  }
)
check("apply", ok, true)
check("apply writes the pin", written["viewer/package.json"], package("24.19.5"))
check(
  "apply commands",
  table.concat(commands, "\n"),
  "mise -C '/home/it'\\''s' which aube\npwd -P\n'/opt/aube/bin/aube' install --lockfile-only --dir '/tmp/copy/viewer' >&2"
)
local function never(name)
  return function()
    error(name .. " must not run")
  end
end
local failed, message = types_node.apply({ changes = { { to = "24.19.5" } } }, {
  read = function()
    return "{}"
  end,
  write = never("write"),
  exec = never("exec"),
  root = never("root"),
})
check("apply without a pin", failed, false)
check("apply without a pin, message", message, "No @types/node in viewer/package.json")
