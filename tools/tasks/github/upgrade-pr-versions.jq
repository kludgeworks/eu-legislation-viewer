# SPDX-License-Identifier: MIT
# Reads {body, patches} of a mise upgrade pull request and writes its body, with each table cell that is a
# commit SHA of an action written as "v5.7.0 (c722c74)". The version is the pin comment on that action's uses:
# line in the patches. A cell with no such comment, and every other line, stay byte for byte.
([.patches[] | splits("\n")
	| capture("^[-+ ][ \\t]*(- )?uses:[ \\t]*['\"]?(?<name>[\\w./-]+)@(?<sha>[0-9a-f]{40})['\"]?[ \\t]*#[ \\t]*(?<version>v?[0-9][^ \\t]*)")
	| {key: "\(.name)@\(.sha)", value: .version}] | from_entries) as $versions
| .body | split("\n") | map(
	if startswith("| ") and endswith(" |") then
		(.[2:-2] | split(" | ")) as $cells
		| [$cells[0]] + [$cells[1:][] | ($versions["\($cells[0])@\(.)"] // null) as $version
			| if $version then "\($version) (\(.[:7]))" else . end] as $new
		| if $new == $cells then . else "| " + ($new | join(" | ")) + " |" end
	else . end)
| join("\n")
