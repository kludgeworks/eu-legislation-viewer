#!/usr/bin/env bash
# SPDX-License-Identifier: MIT
#MISE description="Check the Flyway migrations' names, and that released ones are unchanged"
#MISE quiet=true
#MISE sources=["viewer/src/main/resources/db/migration/**/*", "tools/tasks/lint/db-migrations.bash", ".git/packed-refs", ".git/refs/tags/**"]
#MISE outputs={auto=true}
#USAGE include file="$MISE_CONFIG_ROOT/tools/tasks/lint/db-migrations.usage.kdl"
# Bash 3.2+: runs on macOS's own Bash.
set -euo pipefail

ui_prefix=lint:db-migrations
# shellcheck source=tools/lib/ui.bash
source "$(dirname "${BASH_SOURCE[0]}")/../../lib/ui.bash"

root=${REPO_ROOT:-$(cd "$(dirname "$0")/../../.." && pwd)}
cd "$root"
migrations=viewer/src/main/resources/db/migration
root_module=__root # Spring Modulith's own migrations
tab=$'\t'

latest_tag() {
	git tag --list --sort=version:refname | grep -E '^v20[0-9]{2}\.(0[1-9]|1[0-2])\.[0-9]+$' |
		tail -n 1 || true
}

# A release commit later than the latest tag, not tagged yet
pending_release() {
	local tag=$1 subject
	local pattern='^chore\(release\): prepare v(20[0-9]{2}\.(0[1-9]|1[0-2])\.[0-9]+)$'
	while IFS= read -r subject; do
		[[ "$subject" =~ $pattern ]] || continue
		[[ -z "$tag" || "$(version_key "${BASH_REMATCH[1]}")" > "$(version_key "${tag#v}")" ]] || continue
		echo "${BASH_REMATCH[1]}"
		return 0
	done < <(git log --format='%s' ${tag:+"$tag..HEAD"})
}

check_released() {
	local tag=$1 path
	while IFS= read -r path; do
		[[ -n "$path" ]] || continue
		# Flyway reruns a changed repeatable migration by design
		[[ "${path##*/}" != R__* ]] || continue
		if ! git diff --quiet "$tag" -- "$path"; then
			die "A released migration changed: $path differs from released tag $tag" restore "git checkout $tag -- $path"
		fi
	done < <(git ls-tree -r --name-only "$tag" -- "$migrations")
	info "Released migrations are unchanged" version "$tag"
}

# hk's files (none: all) and their modules, each checked whole
selection='' scope=''

selected() {
	[[ -z "$selection" ]] || grep -qxF -- "$1" <<<"$selection"
}

in_scope() {
	[[ -z "$selection" ]] || grep -qxF -- "$1" <<<"$scope"
}

problem() {
	if selected "$1"; then
		problems="$problems$1: $2\n"
	fi
}

description() {
	echo "$1" | tr '[:upper:]' '[:lower:]' | sed -E 's/[^a-z0-9]+/_/g; s/^_+//; s/_+$//'
}

# zero-padded, so that sort orders the parts as numbers
version_key() {
	local part key=''
	for part in $(echo "$1" | tr '._' '  '); do
		key="$key$(printf '%09d' "$((10#$part))")."
	done
	echo "$key"
}

module_word() {
	local module=${1%/*}
	module=${module##*/}
	[[ "$module" = "$root_module" ]] || echo "$module"
}

with_module() {
	local module
	module=$(module_word "$1")
	if [[ -z "$module" || "$2" = "$module" || "$2" = "$module"_* ]]; then
		echo "$2"
	else
		echo "${module}_$2"
	fi
}

# Prints: order (0 NEXT_, 1 numbered, 2 unnumbered), key, directory, description, path
pending() {
	local tag=$1 path relative name stem class key summary problems='' landed
	landed=$(pending_release "$tag")
	while IFS= read -r path; do
		if ! selected "$path" && ! in_scope "${path%/*}"; then
			continue
		fi
		relative=${path#"$migrations"/}
		if [[ "$relative" != */* || "$relative" == */*/* ]]; then
			problem "$path" "not in a module's directory ($migrations/<module>/)"
			continue
		fi
		if [[ -n "$tag" ]] && git cat-file -e "$tag:$path" 2>/dev/null; then
			continue
		fi
		name=${path##*/}
		if [[ -n "$landed" && "$name" =~ ^V${landed//./_}_[0-9]{3}__[a-z0-9_]+\.sql$ ]]; then
			continue
		fi
		if [[ ! "$name" =~ \.[Ss][Qq][Ll]$ ]]; then
			problem "$path" "not a migration (.sql)"
			continue
		fi
		stem=${name%.*}
		if [[ "$stem" =~ ^[Rr]__ ]]; then
			if [[ "$stem" != "R__$(with_module "$path" emptied)" ]]; then
				problem "$path" "a repeatable migration other than R__$(with_module "$path" emptied).sql, which empties its module"
			fi
			continue
		elif [[ "$stem" =~ ^[Nn][Ee][Xx][Tt]_*([0-9]+)(_+(.*))?$ ]]; then
			class=0 key=$(version_key "${BASH_REMATCH[1]}") summary=${BASH_REMATCH[3]}
		elif [[ "$stem" =~ ^[Vv]?([0-9]+([._][0-9]+)*)(_+(.*))?$ ]]; then
			class=1 key=$(version_key "${BASH_REMATCH[1]}") summary=${BASH_REMATCH[4]}
		else
			class=2 key=- summary=$stem # read joins empty fields between tabs
		fi
		summary=$(description "$summary")
		if [[ -z "$summary" ]]; then
			problem "$path" "no description: name what it does (NEXT_<NNN>__<description>.sql)"
			continue
		fi
		summary=$(with_module "$path" "$summary")
		if [[ ${#summary} -gt 200 ]]; then
			problem "$path" "a description over 200 characters, more than Flyway keeps"
			continue
		fi
		printf '%s\t%s\t%s\t%s\t%s\n' "$class" "$key" "${path%/*}" "$summary" "$path"
	done < <(find "$migrations" -mindepth 1 \( -type f -o -type l \) | LC_ALL=C sort)
	if [[ -n "$problems" ]]; then
		log error "$(printf "These can't be named:\n%b" "$problems")"
		return 1
	fi
}

# Prints: from, to
renames() {
	local lines=$1 class key module summary path number=0 previous='' clashes target
	clashes=$(echo "$lines" | awk -F "$tab" '
		$1 == 0 { k = $3 "\t" $2; paths[k] = paths[k] "\n  " $5; n[k]++ }
		$1 == 2 { unnumbered[$3] = unnumbered[$3] "\n  " $5; u[$3]++ }
		END {
			for (k in paths) if (n[k] > 1) printf "one number, so which runs first?%s\n", paths[k]
			for (m in unnumbered) if (u[m] > 1) printf "no numbers, so which runs first?%s\n", unnumbered[m]
		}')
	if [[ -n "$clashes" ]]; then
		log error "$(printf "Name these NEXT_<NNN>__<description>.sql in the order they run:\n%s" "$clashes")"
		return 1
	fi
	while IFS="$tab" read -r class key module summary path; do
		[[ -n "$path" ]] || continue
		if [[ "$module" != "$previous" ]]; then
			previous=$module
			number=0
		fi
		number=$((number + 1))
		target="$module/NEXT_$(printf '%03d' "$number")__$summary.sql"
		if [[ "$target" != "$path" ]]; then
			printf '%s\t%s\n' "$path" "$target"
		fi
	done < <(echo "$lines" | LC_ALL=C sort -t "$tab" -k3,3 -k1,1n -k2,2)
}

move() {
	if git ls-files --error-unmatch -- "$1" >/dev/null 2>&1; then
		git mv -- "$1" "$2"
	else
		mv -- "$1" "$2"
	fi
}

# Through temporary names, so that one may take a name another gives up
apply() {
	local from to
	while IFS="$tab" read -r from to; do
		move "$from" "$to.renaming"
	done <<<"$1"
	while IFS="$tab" read -r from to; do
		move "$to.renaming" "$to"
		info "Renamed" from "$from" to "${to##*/}"
	done <<<"$1"
}

check_final() {
	local invalid duplicates
	invalid=$(find "$migrations" -mindepth 1 \( -type f -o -type l \) |
		grep -Ev "^$migrations/[^/]+/(V20[0-9]{2}_(0[1-9]|1[0-2])_[0-9]+_[0-9]{3}__[a-z0-9]+(_[a-z0-9]+)*|R__([a-z0-9]+_)?emptied)\.sql$" || true)
	if [[ -n "$invalid" ]]; then
		die "$(printf 'Not named as released migrations are:\n%s' "$invalid")"
	fi
	duplicates=$(find "$migrations" -type f -name '*.sql' | sed -E 's#^(.*)/([^/]+)__.*$#\1/\2#' | sort | uniq -d)
	if [[ -n "$duplicates" ]]; then
		die "$(printf 'Migration versions used twice:\n%s' "$duplicates")"
	fi
	info "Every migration has its released name, each version once"
}

main() {
	local tag lines planned
	[[ ${usage_fix:-false} != true || ${usage_final:-false} != true ]] || die "--fix and --final don't go together"
	[[ ${usage_final:-false} != true || -z "$selection" ]] || die "--final checks every migration: no files"
	tag=$(latest_tag)
	if [[ -z "$tag" ]]; then
		info "No release yet: no released migrations to compare"
	else
		check_released "$tag"
	fi

	if [[ ${usage_final:-false} = true ]]; then
		check_final
		return
	fi

	lines=$(pending "$tag") || exit 1
	planned=$(renames "$lines") || exit 1
	if [[ -z "$planned" ]]; then
		info "Every pending migration is named NEXT_<NNN>__<description>.sql"
	elif [[ ${usage_fix:-false} = true ]]; then
		apply "$planned"
	else
		die "$(
			echo "Misnamed: mise run lint:db-migrations --fix renames them"
			while IFS="$tab" read -r from to; do
				echo "  $from -> ${to##*/}"
			done <<<"$planned"
		)"
	fi
}

if [[ ${BASH_SOURCE[0]} = "$0" ]]; then
	# run directly (the release, CI, hk): no usage to parse the arguments
	for arg in "$@"; do
		case $arg in
		--fix) usage_fix=true ;;
		--final) usage_final=true ;;
		-*) die "unknown argument: $arg" ;;
		*)
			selection="$selection${selection:+$'\n'}$arg"
			scope="$scope${scope:+$'\n'}${arg%/*}"
			;;
		esac
	done
	main
fi
