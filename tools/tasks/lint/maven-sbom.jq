# SPDX-License-Identifier: MIT
# Reads a lock of rules_jvm_external (version 3 or 4) and writes its Maven artifacts as a CycloneDX 1.5 SBOM.
# Version 4 has a row for each file, with the coordinate "group:artifact:version[:classifier][@packaging]".
{
	bomFormat: "CycloneDX",
	specVersion: "1.5",
	version: 1,
	components: [
		if .version == "4" then
			[.artifacts[][0] | split("@")[0] | split(":") | {group: .[0], name: .[1], version: .[2]}] | unique[]
		else
			.artifacts | to_entries[] | select(.value.version)
			| (.key | split(":")) as [$group, $name]
			| {group: $group, name: $name, version: .value.version}
		end
		| {
			type: "library",
			group,
			name,
			version,
			purl: "pkg:maven/\(.group)/\(.name)@\(.version)"
		}
	]
}
