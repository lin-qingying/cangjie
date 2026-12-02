#!/usr/bin/env python3
"""Run ktlint per file and fail only for findings on changed Kotlin lines."""

import argparse
import re
import subprocess
import sys
from pathlib import Path


REPORT_LINE = re.compile(r"(?P<path>.+?):(?P<line>\d+):(?P<column>\d+):\s+(?P<message>.+)$")
HUNK_HEADER = re.compile(r"^@@ -\d+(?:,\d+)? \+(?P<start>\d+)(?:,(?P<count>\d+))? @@")
SUMMARY_HEADER = "Summary error count (descending) by rule:"
SUMMARY_ENTRY = re.compile(r"\s+[\w:-]+:\s+\d+$")
AUTOCORRECT_WARNING = re.compile(
    r".*WARN .*KtlintCommandLine -- Lint has found errors than can be autocorrected using 'ktlint --format'$"
)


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


def known_summary_line(line: str) -> bool:
    return (
        not line.strip()
        or line == SUMMARY_HEADER
        or SUMMARY_ENTRY.fullmatch(line) is not None
        or AUTOCORRECT_WARNING.fullmatch(line) is not None
    )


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
    files = [item for item in args.files_file.read_bytes().split(b"\0") if item]
    findings: list[str] = []
    tool_errors: list[str] = []
    report_lines: list[str] = []

    for raw_path in files:
        path = raw_path.decode(errors="surrogateescape")
        try:
            result = subprocess.run(
                [str(ktlint), path],
                cwd=repo_root,
                text=True,
                capture_output=True,
                errors="replace",
                check=False,
            )
        except OSError as error:
            tool_errors.append(f"{path}: could not run ktlint: {error}")
            continue

        output = result.stdout + result.stderr
        report_lines.append(output)
        file_findings = 0
        for line in output.splitlines():
            match = REPORT_LINE.search(line)
            if match is None:
                if not known_summary_line(line):
                    tool_errors.append(f"{path}: unrecognized ktlint output: {line}")
                continue

            reported_path = normalized_path(match.group("path"), repo_root)
            if reported_path != normalized_path(path, repo_root):
                tool_errors.append(
                    f"{path}: ktlint reported a finding for unexpected path {reported_path}"
                )
                continue

            file_findings += 1
            line_number = int(match.group("line"))
            if line_number in changed.get(reported_path, set()):
                findings.append(
                    f"{reported_path}:{line_number}:{match.group('column')}: {match.group('message')}"
                )

        if result.returncode == 0 and file_findings:
            tool_errors.append(f"{path}: ktlint returned success while reporting findings")
        elif result.returncode == 1 and not file_findings:
            tool_errors.append(f"{path}: ktlint returned 1 without a parseable finding")
        elif result.returncode not in (0, 1):
            tool_errors.append(f"{path}: ktlint exited with status {result.returncode}")

    args.report.write_text("".join(report_lines), errors="replace")

    if tool_errors:
        print("ktlint invocation or output errors:", file=sys.stderr)
        print("\n".join(tool_errors), file=sys.stderr)
        print(args.report.read_text(errors="replace"), file=sys.stderr)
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
