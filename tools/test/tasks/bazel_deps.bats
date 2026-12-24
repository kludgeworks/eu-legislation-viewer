#!/usr/bin/env bats
# SPDX-License-Identifier: MIT
# The hooks of tools/mise-plugins/bazel-deps, run by LuaJIT as mise runs them, on fixtures: no network.

load test_helper
bats_require_minimum_version 1.5.0

files=(MODULE.bazel MODULE.bazel.lock tools/build/maven_install.json tools/build/pmd_maven_install.json)

setup() {
	make_repo
	write MODULE.bazel 'bazel_dep(name = "rules_java", version = "9.9.0")
maven.install(artifacts = [
    "net.sf.saxon:Saxon-HE:13.1",
])
'
	write MODULE.bazel.lock lock
	write tools/build/maven_install.json '{"repositories": {"https://repo1.maven.org/maven2/": []}}'
	write tools/build/pmd_maven_install.json '{}'
	write zz-last-file deleted
	commit
	rm "$repo/zz-last-file"
	work="$BATS_TEST_TMPDIR/work"
	mkdir -p "$work/tools/build"
	for f in "${files[@]}"; do cp "$repo/$f" "$work/$f"; done
	http="$BATS_TEST_TMPDIR/http"
	mkdir -p "$http/bcr.bazel.build/modules/rules_java" "$http/repo1.maven.org/maven2/net/sf/saxon/Saxon-HE"
	echo '{"versions": ["9.9.0", "9.10.0"]}' >"$http/bcr.bazel.build/modules/rules_java/metadata.json"
	echo '<versioning><versions><version>13.1</version><version>13.2</version></versions>' \
		>"$http/repo1.maven.org/maven2/net/sf/saxon/Saxon-HE/maven-metadata.xml"
	stub mise 'echo "{\"skips\": [{\"artifact\": \"rules_java\", \"versions\": [\"9.8.0\"], \"reason\": \"x\"}]}"'
	# Each pin writes the name of its target into its lock file.
	stub bazel 'case "$*" in
	*@maven//:pin*) echo maven >tools/build/maven_install.json ;;
	*@pmd_maven//:pin*) echo pmd >tools/build/pmd_maven_install.json ;;
	*mod\ deps*) echo module >MODULE.bazel.lock ;;
esac
[ -z "${BAZEL_FAILS:-}" ]'
}

hook() {
	(cd "$work" && MISE_DEPS_ROOT="$repo" HTTP_DIR="$http" "$project/$LUAJIT" \
		"$project/tools/mise-plugins/bazel-deps/test/hooks.lua" "$project/tools/mise-plugins/bazel-deps" "$@")
}

@test "plan offers the newer versions of the fixtures" {
	run --separate-stderr hook plan

	[ "$status" -eq 0 ]
	[ "$output" = "rules_java 9.9.0 9.10.0 false
net.sf.saxon:Saxon-HE 13.1 13.2 false" ]
	[[ $stderr = *"rules_java: entry can be removed from .config/dependency-skips.pkl"* ]] || false
}

@test "apply writes the pins and the locks into the work files only" {
	hook plan >"$BATS_TEST_TMPDIR/plan"

	run hook apply <"$BATS_TEST_TMPDIR/plan"

	[ "$status" -eq 0 ]
	grep -q '"rules_java", version = "9.10.0"' "$work/MODULE.bazel"
	grep -q '"net.sf.saxon:Saxon-HE:13.2"' "$work/MODULE.bazel"
	[ "$(cat "$work/tools/build/maven_install.json" "$work/tools/build/pmd_maven_install.json" "$work/MODULE.bazel.lock")" = "maven
pmd
module" ]
	[ "$(git -C "$repo" status --porcelain)" = " D zz-last-file" ]
}

@test "apply fails and keeps the locks when Bazel fails" {
	hook plan >"$BATS_TEST_TMPDIR/plan"

	BAZEL_FAILS=1 run hook apply <"$BATS_TEST_TMPDIR/plan"

	[ "$status" -eq 1 ]
	[ "$(cat "$work/MODULE.bazel.lock")" = lock ]
}
