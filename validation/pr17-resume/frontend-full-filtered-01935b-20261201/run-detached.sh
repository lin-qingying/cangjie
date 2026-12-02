#!/usr/bin/env bash
set -euo pipefail
cd /workspace/cangjie
log='validation/pr17-resume/frontend-full-filtered-01935b-20261201/gradle.log'
status='validation/pr17-resume/frontend-full-filtered-01935b-20261201/exit-status.txt'
script='validation/pr17-resume/frontend-full-filtered-01935b-20261201/command.sh'
rm -f "$status" "$status.tmp"
nohup bash -c 'set +e; bash "$1" > "$2" 2>&1; result=$?; printf "%s\n" "$result" > "$3.tmp"; mv "$3.tmp" "$3"; exit "$result"' _ "$script" "$log" "$status" </dev/null >/dev/null 2>&1 &
printf '%s\n' "$!" > validation/pr17-resume/frontend-full-filtered-01935b-20261201/run.pid
printf 'started_pid=%s\n' "$(cat validation/pr17-resume/frontend-full-filtered-01935b-20261201/run.pid)"
