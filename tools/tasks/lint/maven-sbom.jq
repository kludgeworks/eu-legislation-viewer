# SPDX-License-Identifier: MIT
# Reads a lock of rules_jvm_external (version 3) and writes its Maven artifacts as a CycloneDX 1.5 SBOM.
{
	bomFormat: "CycloneDX",
	specVersion: "1.5",
	version: 1,
	components: [
		.artifacts | to_entries[] | select(.value.version)
		| (.key | split(":")) as [$group, $name]
		| {
			type: "library",
			group: $group,
			name: $name,
			version: .value.version,
			purl: "pkg:maven/\($group)/\($name)@\(.value.version)"
		}
	]
}
