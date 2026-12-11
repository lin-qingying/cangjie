#!/usr/bin/env python3
"""Run ktlint per file and fail only for findings on changed Kotlin lines."""

import argparse
import json
import re
import subprocess
import sys
import tempfile
from pathlib import Path


HUNK_HEADER = re.compile(r"^@@ -\d+(?:,\d+)? \+(?P<start>\d+)(?:,(?P<count>\d+))? @@")
BATCH_SIZE = 100


def git(*args: str) -> str:
    return subprocess.check_output(["git", *args], text=True)


def normalized_path(raw_path: str, repo_root: Path) -> str:
    path = Path(raw_path.strip())
    if path.is_absolute():
        try:
            path = path.resolve().relative_to(repo_root)
        except ValueError:
            return raw_path
    return path.as_posix().removeprefix("./")


def changed_lines(base: str, head: str, repo_root: Path) -> dict[str, set[int]]:
    if base and set(base) == {"0"}:
        result = {}
        for raw_path in git("ls-files", "-z", "--", "*.kt", "*.kts").split("\0"):
            if not raw_path:
                continue
            path = normalized_path(raw_path, repo_root)
            line_count = len((repo_root / path).read_text(errors="replace").splitlines())
            result[path] = set(range(1, line_count + 1))
        return result

    revision = base if head == "WORKTREE" else f"{base}...{head}"
    diff = git(
        "diff",
        "--no-color",
        "--no-ext-diff",
        "--unified=0",
        "--diff-filter=ACMR",
        revision,
        "--",
        "*.kt",
        "*.kts",
    )
    result: dict[str, set[int]] = {}
    current_path: str | None = None
    for line in diff.splitlines():
        if line.startswith("+++ b/"):
            current_path = normalized_path(line[6:], repo_root)
            result.setdefault(current_path, set())
            continue
        match = HUNK_HEADER.match(line)
        if match is None or current_path is None:
            continue
        start = int(match.group("start"))
        count = 1 if match.group("count") is None else int(match.group("count"))
        changed = (start, start + 1) if count == 0 else range(start, start + count)
        result[current_path].update(changed)
    return result


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--base", required=True)
    parser.add_argument("--head", required=True)
    parser.add_argument("--files-file", required=True, type=Path)
    parser.add_argument("--ktlint", required=True, type=Path)
    parser.add_argument("--report", required=True, type=Path)
    args = parser.parse_args()

    repo_root = Path.cwd().resolve()
    ktlint = args.ktlint if args.ktlint.is_absolute() else repo_root / args.ktlint
    ktlint = ktlint.resolve()
    changed = changed_lines(args.base, args.head, repo_root)
    files = [
        item.decode(errors="surrogateescape")
        for item in args.files_file.read_bytes().split(b"\0")
        if item
    ]
    findings: list[str] = []
    tool_errors: list[str] = []
    report_lines: list[str] = []

    for start in range(0, len(files), BATCH_SIZE):
        batch = files[start : start + BATCH_SIZE]
        with tempfile.NamedTemporaryFile(suffix=".json", delete=False) as temp_file:
            json_path = Path(temp_file.name)
        try:
            try:
                result = subprocess.run(
                    [str(ktlint), f"--reporter=json,output={json_path}", *batch],
                    cwd=repo_root,
                    text=True,
                    capture_output=True,
                    errors="replace",
                    check=False,
                )
            except OSError as error:
                tool_errors.append(f"batch {start}: could not run ktlint: {error}")
                continue

            if result.returncode not in (0, 1):
                tool_errors.append(
                    f"batch {start}: ktlint exited with status {result.returncode}: {result.stderr.strip()}"
                )
                continue

            raw_json = json_path.read_text(encoding="utf-8", errors="replace").strip() if json_path.exists() else ""
            if not raw_json:
                if result.returncode == 1:
                    tool_errors.append(
                        f"batch {start}: ktlint returned 1 without JSON output: {(result.stdout + result.stderr).strip()}"
                    )
                continue

            try:
                entries = json.loads(raw_json)
            except json.JSONDecodeError as error:
                tool_errors.append(f"batch {start}: invalid ktlint JSON output: {error}")
                report_lines.append(raw_json + "\n" + result.stderr)
                continue
        finally:
            json_path.unlink(missing_ok=True)

        expected_paths = {normalized_path(path, repo_root) for path in batch}
        for entry in entries:
            reported_path = normalized_path(entry.get("file", ""), repo_root)
            if reported_path not in expected_paths:
                tool_errors.append(
                    f"ktlint reported a finding for unexpected path {reported_path}"
                )
                continue
            for error in entry.get("errors", []):
                line_number = int(error["line"])
                column = int(error["column"])
                rule = error.get("rule", "")
                message = error.get("message", "").replace("\n", " ")
                suffix = f" ({rule})" if rule else ""
                formatted = f"{reported_path}:{line_number}:{column}: {message}{suffix}"
                report_lines.append(formatted + "\n")
                if line_number in changed.get(reported_path, set()):
                    findings.append(formatted)

    args.report.write_text("".join(report_lines), errors="replace")

    if tool_errors:
        print("ktlint invocation or output errors:", file=sys.stderr)
        print("\n".join(tool_errors), file=sys.stderr)
        return 1

    if findings:
        print("ktlint violations on changed lines:")
        print("\n".join(findings))
        return 1

    print(f"ktlint checked {len(files)} changed Kotlin file(s).")
    print("No changed-line ktlint violations.")
    return 0


if __name__ == "__main__":
    sys.exit(main())
