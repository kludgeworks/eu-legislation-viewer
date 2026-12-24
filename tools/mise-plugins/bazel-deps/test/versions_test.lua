-- SPDX-License-Identifier: MIT
local versions = require("versions")

local function check(name, actual, expected)
  if actual ~= expected then
    io.stderr:write(name .. ": expected " .. tostring(expected) .. ", got " .. tostring(actual) .. "\n")
    os.exit(1)
  end
end

check("is_release 1.2.3", versions.is_release("1.2.3"), true)
check("is_release 7", versions.is_release("7"), true)
check("is_release 1.2.3.4", versions.is_release("1.2.3.4"), false)
check("is_release 1.0.0-rc1", versions.is_release("1.0.0-rc1"), false)
check("is_release 2.1.1794214635", versions.is_release("2.1.1794214635"), true)

local n = versions.numbers("4.1")
check("numbers 4.1 major", n[1], 4)
check("numbers 4.1 minor", n[2], 1)
check("numbers 4.1 patch", n[3], 0)
check("numbers 4.1 count", #n, 3)

check("scheme 20240101.1", versions.scheme("20240101.1"), "date")
check("scheme 2024.1", versions.scheme("2024.1"), "year")
check("scheme 1999.2", versions.scheme("1999.2"), "year")
check("scheme 3000.1", versions.scheme("3000.1"), "release")
check("scheme 30000101.1", versions.scheme("30000101.1"), "release")
check("scheme 1.2.3", versions.scheme("1.2.3"), "release")

check("newer 1.10.0 1.9.9", versions.newer("1.10.0", "1.9.9"), true)
check("newer 1.9.9 1.10.0", versions.newer("1.9.9", "1.10.0"), false)
check("newer 2 2.0.0", versions.newer("2", "2.0.0"), false)
check("newer 2.0.1 2", versions.newer("2.0.1", "2"), true)

check("max", versions.max({ "1.2.0", "1.10.0", "1.9.0" }), "1.10.0")
check("max keeps the string", versions.max({ "2", "1.9" }), "2")
check("max empty", versions.max({}), nil)

print("versions_test: ok")
