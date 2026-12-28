#!/usr/bin/env bash
set -euo pipefail

repo_root=$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)
cd "$repo_root"

timeout_seconds=${SMOKE_TIMEOUT:-300}
stop_timeout_seconds=${SMOKE_STOP_TIMEOUT:-60}
log_file="build/smoke-server.log"
fifo="build/smoke-server.stdin"
server_pid=""

mkdir -p build run

if ! grep -qs '^eula=true' run/eula.txt; then
	printf '# Accepted for the headless smoke test.\neula=true\n' > run/eula.txt
fi

rm -f "$log_file" "$fifo"
mkfifo "$fifo"

cleanup() {
	if [[ -n "$server_pid" ]] && kill -0 "$server_pid" 2>/dev/null; then
		kill -TERM "$server_pid" 2>/dev/null || true
		wait "$server_pid" 2>/dev/null || true
	fi
	exec 3>&- 2>/dev/null || true
	rm -f "$fifo"
}
trap cleanup EXIT

exec 3<>"$fifo"
./gradlew runServer --console=plain <"$fifo" >"$log_file" 2>&1 &
server_pid=$!

printf 'Starting dev server for smoke test (timeout %ss)\n' "$timeout_seconds"
deadline=$((SECONDS + timeout_seconds))
mod_loaded=0
done_seen=0

while (( SECONDS < deadline )); do
	if ! kill -0 "$server_pid" 2>/dev/null; then
		printf 'Server exited before it became ready\n' >&2
		tail -n 100 "$log_file" >&2 || true
		exit 1
	fi

	if (( mod_loaded == 0 )) && grep -Fq "dekub's storage solutions loaded" "$log_file"; then
		mod_loaded=1
	fi
	if (( done_seen == 0 )) && grep -Fq "Done (" "$log_file"; then
		done_seen=1
	fi

	if (( mod_loaded == 1 && done_seen == 1 )); then
		break
	fi
	sleep 1
done

if (( mod_loaded == 0 || done_seen == 0 )); then
	printf 'Timed out waiting for server startup markers\n' >&2
	tail -n 100 "$log_file" >&2 || true
	exit 1
fi

printf 'Server reached Done, requesting graceful stop\n'
printf 'stop\n' >&3

stop_deadline=$((SECONDS + stop_timeout_seconds))
while kill -0 "$server_pid" 2>/dev/null && (( SECONDS < stop_deadline )); do
	sleep 1
done

if kill -0 "$server_pid" 2>/dev/null; then
	printf 'Server did not stop within %ss\n' "$stop_timeout_seconds" >&2
	tail -n 100 "$log_file" >&2 || true
	exit 1
fi

if wait "$server_pid"; then
	server_status=0
else
	server_status=$?
fi
server_pid=""

if (( server_status != 0 )); then
	printf 'Server exited with status %s\n' "$server_status" >&2
	tail -n 100 "$log_file" >&2 || true
	exit 1
fi

if grep -Eq 'Encountered an unexpected exception|A mod crashed on startup' "$log_file"; then
	printf 'Server log contains a fatal error\n' >&2
	tail -n 100 "$log_file" >&2 || true
	exit 1
fi

if ! grep -Fq 'Stopping server' "$log_file"; then
	printf 'Server did not log a graceful stop\n' >&2
	tail -n 100 "$log_file" >&2 || true
	exit 1
fi

printf 'Server smoke test passed\n'
