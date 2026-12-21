#!/usr/bin/env bats
# SPDX-License-Identifier: MIT

load test_helper

jar=bazel-out/fastbuild/bin/viewer/viewer-app.jar

setup() {
	make_repo
	# bazel build leaves Spring Boot's jar in the execution root, read-only as Bazel's outputs are
	stub bazel "echo \"\$*\" >>$BATS_TEST_TMPDIR/bazel.calls
	case \$1 in
	info) echo $BATS_TEST_TMPDIR/execroot ;;
	cquery) echo $jar ;;
	*) cd $BATS_TEST_TMPDIR/execroot && mkdir -p $(dirname "$jar") && rm -f $jar && printf 'the jar' >$jar && chmod 0444 $jar ;;
	esac"
	mkdir -p "$BATS_TEST_TMPDIR/execroot"
}

artifact() {
	run env REPO_ROOT="$repo" "$@" "$project/tools/tasks/release/artifact.bash"
}

@test "builds the JAR with the version embedded" {
	artifact usage_version=2026.11.0

	[ "$status" -eq 0 ]
	[ "$(head -n 1 "$BATS_TEST_TMPDIR/bazel.calls")" = "build --embed_label=2026.11.0 --stamp //viewer:jar" ]
}

@test "writes the JAR and its checksum to dist" {
	artifact usage_version=2026.11.0

	[ "$status" -eq 0 ]
	[ "$(cat "$repo/dist/kludgeworks-viewer-2026.11.0.jar")" = "the jar" ]
	(cd "$repo" && shasum -a 256 -c dist/kludgeworks-viewer-2026.11.0.jar.sha256)
}

@test "replaces an earlier build of the same version" {
	artifact usage_version=2026.11.0
	artifact usage_version=2026.11.0

	[ "$status" -eq 0 ]
}

@test "requires a version" {
	artifact

	[ "$status" -ne 0 ]
	[ ! -e "$BATS_TEST_TMPDIR/bazel.calls" ]
}
