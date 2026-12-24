-- SPDX-License-Identifier: MIT
-- The release date is the Last-Modified header, because Maven metadata and the Bazel registry give none; no date means not offered.
local dates = require("dates")

local function check(name, actual, expected)
  assert(actual == expected, name .. ": expected " .. tostring(expected) .. ", got " .. tostring(actual))
end

-- A head that answers each URL with a Last-Modified header from a map (nil = 404), and records the URLs.
local function fake_head(answers)
  local asked = {}
  return function(url)
    asked[#asked + 1] = url
    return answers[url] and { ["last-modified"] = answers[url] ~= "" and answers[url] or nil }
  end,
    asked
end

-- header_fetcher: the fake http answers with the status at the end of the URL.
local head = dates.header_fetcher({
  head = function(request)
    return { status_code = tonumber(request.url:match("(%d+)$")), headers = { ["last-modified"] = "x" } }
  end,
})
check("header_fetcher 200", head("https://x.example/200")["last-modified"], "x")
check("header_fetcher 404", head("https://x.example/404"), nil)
local ok, message = pcall(head, "https://x.example/500")
check("header_fetcher 500", not ok and message:find("HEAD https://x.example/500 returned 500", 1, true) ~= nil, true)
check("rfc3339 nullaway", dates.rfc3339("Mon, 16 Nov 2026 23:15:08 GMT"), "2026-11-16T23:15:08Z")
check("rfc3339 rules_java", dates.rfc3339("Tue, 25 Aug 2026 10:14:15 GMT"), "2026-08-25T10:14:15Z")
check("rfc3339 one-digit day", dates.rfc3339("Sat, 5 Dec 2026 01:02:03 GMT"), "2026-12-05T01:02:03Z")
check("rfc3339 other text", dates.rfc3339("soon"), nil)
-- maven: a 404 goes to the next repository, the first that answers wins, a trailing slash is cut.
local path = "/com/uber/nullaway/nullaway/0.14.4/nullaway-0.14.4.pom"
local pom = "https://repo1.maven.org/maven2" .. path
local maven_head, asked = fake_head({ [pom] = "Mon, 16 Nov 2026 23:15:08 GMT" })
local repositories = { "https://b.example/", "https://repo1.maven.org/maven2/", "https://c.example" }
check(
  "maven date",
  dates.maven("com.uber.nullaway:nullaway", "0.14.4", repositories, maven_head),
  "2026-11-16T23:15:08Z"
)
check("maven asked", table.concat(asked, " "), "https://b.example" .. path .. " " .. pom)
check("maven none", dates.maven("com.uber.nullaway:nullaway", "0.14.4", { "https://b.example" }, maven_head), nil)
local no_header = fake_head({ [pom] = "" })
check(
  "maven no header",
  dates.maven("com.uber.nullaway:nullaway", "0.14.4", { "https://repo1.maven.org/maven2/" }, no_header),
  nil
)
local source = "https://bcr.bazel.build/modules/rules_java/9.9.0/source.json"
local module_head = fake_head({ [source] = "Tue, 25 Aug 2026 10:14:15 GMT" })
check("module date", dates.module("rules_java", "9.9.0", module_head), "2026-08-25T10:14:15Z")
check("module none", dates.module("rules_java", "9.9.1", module_head), nil)
-- cutoff: only a string is a cutoff; mise gives JSON null as a userdata.
local cutoff = "2026-12-21T03:12:30.065789Z"
check("cutoff string", dates.cutoff({ cutoff = cutoff }), cutoff)
check("cutoff nil", dates.cutoff({}), nil)
check("cutoff userdata", dates.cutoff({ cutoff = io.stdout }), nil)
-- eligible: to the second; the fraction of the cutoff does not count.
check("eligible before", dates.eligible("2026-12-20T23:59:59Z", cutoff), true)
check("eligible equal", dates.eligible("2026-12-21T03:12:30Z", cutoff), true)
check("eligible after", dates.eligible("2026-12-21T03:12:31Z", cutoff), false)
