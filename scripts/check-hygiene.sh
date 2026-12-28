#!/usr/bin/env bash
set -euo pipefail

repo_root=$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)
cd "$repo_root"

status=0

forbidden_paths=()
mapfile -d '' tracked < <(git ls-files -z)
for file in "${tracked[@]}"; do
	case "$file" in
		run/*|build/*|.gradle/*|logs/*|.local/*|research/repos/*|AGENTS.md)
			forbidden_paths+=("$file")
			;;
		*.class)
			forbidden_paths+=("$file")
			;;
		*.jar)
			if [[ "$file" != "gradle/wrapper/gradle-wrapper.jar" ]]; then
				forbidden_paths+=("$file")
			fi
			;;
	esac
done

if (( ${#forbidden_paths[@]} > 0 )); then
	printf 'Forbidden tracked paths:\n'
	printf '  %s\n' "${forbidden_paths[@]}"
	status=1
fi

mapfile -d '' files < <(git ls-files -z --cached --others --exclude-standard)
em_dash=$'\xe2\x80\x94'
crlf=$'\r'

for file in "${files[@]}"; do
	[[ -e "$file" ]] || continue

	case "$file" in
		*.png|*.jar|*.ogg|*.dat|*.zip)
			continue
			;;
	esac

	if grep -Iq -e "$em_dash" "$file"; then
		printf 'Em dash found in %s:\n' "$file"
		grep -n -I -e "$em_dash" "$file" | head -n 5 | sed 's/^/  /'
		status=1
	fi

	if grep -Iq -e "$crlf" "$file"; then
		printf 'CRLF line endings found in %s\n' "$file"
		status=1
	fi
done

if (( status != 0 )); then
	exit 1
fi

printf 'Repository hygiene checks passed\n'
