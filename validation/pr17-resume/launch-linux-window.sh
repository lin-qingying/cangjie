#!/usr/bin/env bash
# 启动前核实受测 SHA；不允许把同步中的工作树记成新候选窗口。
set -euo pipefail
expected_sha=$1
window=$2
shift 2
cd /toolchains/pr17-linux
actual_sha=$(git rev-parse HEAD)
test "$actual_sha" = "$expected_sha"
test -z "$(git status --porcelain --untracked-files=no)"
printf 'Validated candidate: %s\n' "$actual_sha"
if [[ $# -eq 0 ]]; then
    exec python3 validation/pr17-resume/run-targeted.py "$window"
fi
exec bash validation/pr17-resume/env-linux.sh "$window" "$@"
