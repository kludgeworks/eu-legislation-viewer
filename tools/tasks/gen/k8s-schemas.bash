#!/usr/bin/env bash
# SPDX-License-Identifier: MIT
#MISE description="Fetch again the schemas of the kinds in deploy/k8s, which kubeconform reads from deploy/k8s/schemas: run it after you add a kind or move a pinned source"
#MISE quiet=true
# Bash 3.2+ only: that includes the Bash shipped with supported macOS versions.
set -euo pipefail

ui_prefix=gen:k8s-schemas
# shellcheck source=tools/lib/ui.bash
source "$(dirname "${BASH_SOURCE[0]}")/../../lib/ui.bash"

root=${REPO_ROOT:-$(cd "$(dirname "$0")/../../.." && pwd)}
cd "$root"

# kubeconform's default location (Kubernetes master, strict) and datree's catalog of CRDs, each at a
# pinned commit. kubeconform looks in them in this order, and so does this task.
kubernetes=https://raw.githubusercontent.com/yannh/kubernetes-json-schema/d1c4696e4196b30341bd6831f1eaead0585ce936/master-standalone-strict
crds=https://raw.githubusercontent.com/datreeio/CRDs-catalog/c86448cbf1a840ca62d119259864863897c8748a
dir=deploy/k8s/schemas

tmp_dir=$(mktemp -d)
trap 'rm -rf "$tmp_dir"' EXIT
out=$tmp_dir/schemas
start=$SECONDS

# The apiVersion and kind of each document, one pair a line. Only a key of the document starts a line.
kinds() {
	local program
	# the quoted delimiter keeps the program as it is: it is for awk, not for the shell
	program=$(
		cat <<'AWK'
FNR == 1 || /^---/ { a = ""; k = "" }
/^apiVersion:/ { a = $2 }
/^kind:/ { k = $2 }
a != "" && k != "" { print a, k; a = ""; k = "" }
AWK
	)
	git ls-files -z 'deploy/k8s/*.yaml' 'deploy/k8s/*.yml' |
		xargs -0 awk "$program" |
		sort -u
}

# fetch <url> <file>: 0 when fetched, 1 when the source has no such file. Other faults stop the task.
fetch() {
	local code
	mkdir -p "$(dirname "$2")"
	code=$(curl -sS --retry 3 -o "$tmp_dir/download" -w '%{http_code}' "$1") || die "download failed" url "$1"
	case $code in
	200) ;;
	404) return 1 ;;
	*) die "download failed" url "$1" status "$code" ;;
	esac
	# one line a schema: the file is generated, and is not read as text
	jq -c . "$tmp_dir/download" >"$2"
}

count=0
while read -r api_version kind; do
	case $api_version in
	kustomize.config.k8s.io/*) continue ;; # Kustomize reads these, not Kubernetes
	esac
	group=""
	[[ $api_version == */* ]] && group=${api_version%/*}
	version=${api_version##*/}
	name=$(tr '[:upper:]' '[:lower:]' <<<"$kind")
	# kubeconform's KindSuffix: the first part of the group, and the version
	suffix=-$version
	[[ -n $group ]] && suffix=-${group%%.*}-$version
	path=kubernetes/$name$suffix.json
	if ! fetch "$kubernetes/$name$suffix.json" "$out/$path"; then
		path=crds/$group/${name}_$version.json
		if [[ -z $group ]] || ! fetch "$crds/$group/${name}_$version.json" "$out/$path"; then
			die "no schema in the pinned sources" kind "$kind" apiVersion "$api_version"
		fi
	fi
	info "fetched" schema "$dir/$path" bytes "$(wc -c <"$out/$path" | tr -d ' ')"
	count=$((count + 1))
done < <(kinds)

rm -rf "$dir"
mkdir -p "$(dirname "$dir")"
mv "$out" "$dir"
info "schemas written" dir "$dir" schemas "$count" seconds "$((SECONDS - start))"
