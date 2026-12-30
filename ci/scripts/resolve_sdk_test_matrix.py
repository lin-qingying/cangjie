#!/usr/bin/env python3
"""Resolve SDK compatibility suites into a reproducible Actions matrix."""

from __future__ import annotations

import argparse
import json
import re
import sys
from dataclasses import dataclass
from pathlib import Path
from typing import Any


ROOT = Path(__file__).resolve().parents[2]
MANIFEST = ROOT / "ci/sdk-supported-versions.json"
SUITES = ROOT / "ci/sdk-test-suites.yml"
VERSION = re.compile(r"^\d+\.\d+\.\d+$")
AXIS = re.compile(r"(?m)^\s*//\s*DIAGNOSTIC_VERSION_AXIS:\s*([A-Z_]+)\s*$")
DIRECTIVE = re.compile(r"(?m)^\s*//\s*(TEST_SDK_SUITE|TEST_TAGS|TEST_SDK_COMPONENTS|TEST_PINNED_SDK):\s*(.*?)\s*$")
RANGE = re.compile(r"^\[\s*(\*|\d+\.\d+\.\d+)\s*,\s*(\*|\d+\.\d+\.\d+)\s*([\]\)])$")
COMPARISON = re.compile(r"^(>=|<=|>|<|=)\s*(\d+\.\d+\.\d+)$")
KOTLIN_METADATA = re.compile(r"@(?:[A-Za-z0-9_.]+\.)?SdkTestMetadata\s*\((.*?)\)", re.DOTALL)
GENERATED_METADATA = re.compile(r'@TestMetadata\("([^"]+)"\)')
GENERATED_TAG = re.compile(r'@(?:[A-Za-z_][\w]*\.)*Tag\("([^"]+)"\)')


class MatrixError(RuntimeError):
    pass


def version_tuple(value: str) -> tuple[int, int, int]:
    if not VERSION.fullmatch(value):
        raise MatrixError(f"invalid semantic version '{value}'")
    return tuple(int(part) for part in value.split("."))  # type: ignore[return-value]


def split_top_level(value: str) -> list[str]:
    pieces: list[str] = []
    start = 0
    parentheses = 0
    brackets = 0
    for index, char in enumerate(value):
        if char == "(":
            parentheses += 1
        elif char == ")":
            if parentheses:
                parentheses -= 1
            elif brackets:
                brackets -= 1
        elif char == "[":
            brackets += 1
        elif char == "]" and brackets:
            brackets -= 1
        elif char == "," and not parentheses and not brackets:
            pieces.append(value[start:index].strip())
            start = index + 1
    pieces.append(value[start:].strip())
    return [piece for piece in pieces if piece]


@dataclass(frozen=True)
class Rule:
    axis: str
    operator: str
    lower: str | None = None
    upper: str | None = None
    upper_inclusive: bool = False
    file: str = ""


def parse_rule(raw: str, axis: str, file: Path) -> Rule:
    interval = RANGE.fullmatch(raw.strip())
    if interval:
        lower, upper, closing = interval.groups()
        if lower != "*" and upper != "*":
            lower_tuple, upper_tuple = version_tuple(lower), version_tuple(upper)
            if lower_tuple > upper_tuple or (lower_tuple == upper_tuple and closing != "]"):
                raise MatrixError(f"{file}: empty or reversed version interval '{raw}'")
        return Rule(
            axis=axis,
            operator="interval",
            lower=None if lower == "*" else lower,
            upper=None if upper == "*" else upper,
            upper_inclusive=closing == "]",
            file=file.relative_to(ROOT).as_posix(),
        )
    comparison = COMPARISON.fullmatch(raw.strip())
    if not comparison:
        raise MatrixError(f"{file}: unsupported version rule '{raw}'")
    operator, boundary = comparison.groups()
    return Rule(axis, operator, boundary, boundary, operator in ("<=", "="), file.relative_to(ROOT).as_posix())


def extract_version_rules(file: Path, text: str, suite_id: str, tags: set[str]) -> list[Rule]:
    axes = list(dict.fromkeys(AXIS.findall(text)))
    if len(axes) > 1:
        raise MatrixError(f"{file}: conflicting DIAGNOSTIC_VERSION_AXIS declarations: {axes}")
    axis = axes[0] if axes else None
    if axis is not None and axis not in {"CJC_VERSION", "SDK_VERSION"}:
        raise MatrixError(f"{file}: unknown DIAGNOSTIC_VERSION_AXIS '{axis}'")
    rules: list[Rule] = []
    cursor = 0
    while True:
        start = text.find("<!", cursor)
        if start < 0:
            break
        if text.startswith("<!>", start):
            cursor = start + 3
            continue
        end = text.find("!>", start + 2)
        if end < 0:
            raise MatrixError(f"{file}: unterminated diagnostic marker near offset {start}")
        payload = text[start + 2 : end]
        for entry in split_top_level(payload):
            if "@" not in entry:
                continue
            if axis is None:
                raise MatrixError(f"{file}: versioned diagnostic rule has no DIAGNOSTIC_VERSION_AXIS")
            rule_text = entry.split("@", 1)[1].strip()
            rule_match = RANGE.match(rule_text)
            if rule_match:
                rule_text = rule_match.group(0)
            else:
                rule_text = rule_text.split(",", 1)[0].strip()
            rules.append(parse_rule(rule_text, axis, file))
        cursor = end + 2
    if rules:
        if "sdkRequired" not in tags or "sdkCompatibility" not in tags:
            raise MatrixError(f"{file}: versioned diagnostic rules require sdkRequired and sdkCompatibility tags")
        if not suite_id:
            raise MatrixError(f"{file}: versioned diagnostic rules require TEST_SDK_SUITE")
    return rules


def load_metadata(file: Path, suite_by_id: dict[str, dict[str, Any]]) -> tuple[str | None, set[str], set[str], list[Rule]]:
    text = file.read_text(encoding="utf-8")
    header_lines: list[str] = []
    for line in text.splitlines():
        if not line.strip() or line.lstrip().startswith("//"):
            header_lines.append(line)
        else:
            break
    values: dict[str, list[str]] = {}
    for name, value in DIRECTIVE.findall("\n".join(header_lines)):
        values.setdefault(name, []).append(value.strip())
    for name, declared in values.items():
        if len(set(declared)) > 1:
            raise MatrixError(f"{file}: conflicting {name} declarations: {sorted(set(declared))}")
    suite_id = next(iter(values.get("TEST_SDK_SUITE", [])), None)
    tags = set(re.split(r"[\s,]+", next(iter(values.get("TEST_TAGS", [])), ""))) - {""}
    components = set(re.split(r"[\s,]+", next(iter(values.get("TEST_SDK_COMPONENTS", [])), ""))) - {""}
    if suite_id:
        suite = suite_by_id.get(suite_id)
        if suite is None:
            raise MatrixError(f"{file}: unknown TEST_SDK_SUITE '{suite_id}'")
        if "sdkRequired" not in tags:
            raise MatrixError(f"{file}: TEST_SDK_SUITE requires TEST_TAGS to include sdkRequired")
        if not components:
            raise MatrixError(f"{file}: TEST_SDK_SUITE requires TEST_SDK_COMPONENTS")
        missing = components - set(suite["components"])
        if missing:
            raise MatrixError(f"{file}: suite '{suite_id}' does not cover SDK components {sorted(missing)}")
    if components and not suite_id:
        raise MatrixError(f"{file}: TEST_SDK_COMPONENTS requires TEST_SDK_SUITE")
    if "sdkRequired" in tags and not suite_id:
        raise MatrixError(f"{file}: sdkRequired fixture requires TEST_SDK_SUITE")
    if "sdkCompatibility" in tags and "sdkRequired" not in tags:
        raise MatrixError(f"{file}: sdkCompatibility implies sdkRequired")
    if "sdkCompatibility" in tags and not suite_id:
        raise MatrixError(f"{file}: sdkCompatibility fixture requires TEST_SDK_SUITE")
    if "realProject" in tags and ("sdkCompatibility" not in tags or not suite_id):
        raise MatrixError(f"{file}: realProject fixtures must belong to an SDK compatibility suite")
    rules = extract_version_rules(file, text, suite_id or "", tags)
    return suite_id, tags, components, rules


def gradle_project_directories() -> list[tuple[str, Path]]:
    settings = (ROOT / "settings.gradle.kts").read_text(encoding="utf-8")
    included = re.findall(r"include\(\s*[\"']([^\"']+)[\"']\s*\)", settings)
    projects = {
        ":" + value.lstrip(":"): ROOT.joinpath(*value.lstrip(":").split(":"))
        for value in included
    }
    return sorted(projects.items(), key=lambda item: len(item[1].parts), reverse=True)


def gradle_project_for(file: Path, directories: list[tuple[str, Path]]) -> str:
    for project_path, directory in directories:
        try:
            relative = file.relative_to(directory)
        except ValueError:
            continue
        if relative.parts and relative.parts[0] in {"testData", "test", "tests"}:
            return project_path
    raise MatrixError(f"cannot map SDK test metadata to a Gradle project: {file.relative_to(ROOT)}")


def load_direct_metadata(suite_by_id: dict[str, dict[str, Any]]) -> list[dict[str, Any]]:
    direct_tests: list[dict[str, Any]] = []
    project_dirs = gradle_project_directories()
    for file in ROOT.glob("**/*.kt"):
        if any(part in {"build", ".gradle", ".git"} for part in file.relative_to(ROOT).parts):
            continue
        text = file.read_text(encoding="utf-8", errors="ignore")
        for match in KOTLIN_METADATA.finditer(text):
            body = match.group(1)
            suite_match = re.search(r"suite\s*=\s*\"([^\"]+)\"", body)
            components_match = re.search(r"components\s*=\s*\[([^]]*)\]", body)
            if not suite_match or not components_match:
                raise MatrixError(f"{file}: @SdkTestMetadata requires suite and components")
            suite_id = suite_match.group(1)
            suite = suite_by_id.get(suite_id)
            if suite is None:
                raise MatrixError(f"{file}: @SdkTestMetadata references unknown suite '{suite_id}'")
            components = set(re.findall(r"\"([^\"]+)\"", components_match.group(1)))
            if not components:
                raise MatrixError(f"{file}: @SdkTestMetadata requires at least one component")
            missing = components - set(suite["components"])
            if missing:
                raise MatrixError(f"{file}: suite '{suite_id}' does not cover SDK components {sorted(missing)}")
            sdk_required = not re.search(r"sdkRequired\s*=\s*false", body)
            sdk_compatibility = bool(re.search(r"sdkCompatibility\s*=\s*true", body))
            real_project = bool(re.search(r"realProject\s*=\s*true", body))
            pinned_match = re.search(r"pinnedSdk\s*=\s*\"([^\"]+)\"", body)
            pinned_version = pinned_match.group(1) if pinned_match else None
            if sdk_compatibility and not sdk_required:
                raise MatrixError(f"{file}: sdkCompatibility metadata requires sdkRequired")
            if real_project and not sdk_compatibility:
                raise MatrixError(f"{file}: realProject metadata requires sdkCompatibility")
            if pinned_version and sdk_compatibility:
                raise MatrixError(f"{file}: pinned SDK tests cannot be sdkCompatibility tests")
            required_components = {
                "cjc": re.compile(r"requireCompiler|CjcProcessRunner|(?:bin[/\\])cjc"),
                "stdlib": re.compile(r"requireComponent\s*\(\s*\"stdlib\"|CANGJIE_STDLIB_MODULE|CANGJIE_STDLIB_ROOT"),
                "macro-server": re.compile(r"requireMacroServer|LSPMacroServer|macroServerPath"),
                "macro-runtime": re.compile(r"requireMacroRuntime|libcangjie-std-deriving"),
                "cjd-sidecars": re.compile(r"requireComponent\s*\(\s*\"cjd-sidecars\"|CANGJIE_CJD_SDK_DIR"),
                "cjpm": re.compile(r"cjpmExecutable|(?:^|[/\\])cjpm(?:\.exe)?\b"),
            }
            missing_access_components = [
                component for component, pattern in required_components.items()
                if pattern.search(text) and component not in components
            ]
            if missing_access_components:
                raise MatrixError(
                    f"{file}: @SdkTestMetadata omits SDK components used by this test source: "
                    f"{sorted(missing_access_components)}"
                )
            tags = set(re.findall(r"@(?:[A-Za-z0-9_.]+\.)?Tag\s*\(\s*\"([^\"]+)\"\s*\)", text))
            if sdk_required and "sdkRequired" not in tags:
                raise MatrixError(f"{file}: @SdkTestMetadata requires @Tag(\"sdkRequired\")")
            if sdk_compatibility and "sdkCompatibility" not in tags:
                raise MatrixError(f"{file}: sdkCompatibility metadata requires @Tag(\"sdkCompatibility\")")
            if f"sdkSuite-{suite_id}" not in tags:
                raise MatrixError(f"{file}: @SdkTestMetadata requires @Tag(\"sdkSuite-{suite_id}\")")
            if real_project and "realProject" not in tags:
                raise MatrixError(f"{file}: realProject metadata requires @Tag(\"realProject\")")
            if pinned_version:
                pinned_tag = f"sdkPinned-{pinned_version.replace('.', '_')}"
                if pinned_tag not in tags:
                    raise MatrixError(f"{file}: pinned SDK test requires @Tag(\"{pinned_tag}\")")
                if "sdkPinned" not in tags:
                    raise MatrixError(f"{file}: pinned SDK test requires @Tag(\"sdkPinned\")")
            class_name = re.search(r"\bclass\s+(\w+)", text)
            following = text[match.end():]
            next_metadata = KOTLIN_METADATA.search(following)
            if next_metadata:
                following = following[:next_metadata.start()]
            next_class = re.search(r"\bclass\s+(\w+)", following)
            next_function = re.search(r"\bfun\s+(`[^`]+`|\w+)\s*\(", following)
            method_name = next_function.group(1).strip("`") if next_function else None
            class_level = next_class is not None and (next_function is None or next_class.start() < next_function.start())
            direct_tests.append({
                "test_id": (
                    f"{class_name.group(1)}#<class>" if class_level and class_name
                    else f"{class_name.group(1)}#{method_name}" if class_name and method_name
                    else class_name.group(1) if class_name
                    else file.stem
                ),
                "metadata_scope": "class" if class_level else "method",
                "source": file.relative_to(ROOT).as_posix(),
                "gradle_project": gradle_project_for(file, project_dirs),
                "suite_id": suite_id,
                "components": sorted(components),
                "sdk_required": sdk_required,
                "sdk_compatibility": sdk_compatibility,
                "real_project": real_project,
                "pinned_sdk": pinned_version,
            })
    return direct_tests


def gradle_project_for_generated(file: Path, directories: list[tuple[str, Path]]) -> str:
    for project_path, directory in directories:
        try:
            file.relative_to(directory)
        except ValueError:
            continue
        return project_path
    raise MatrixError(f"cannot map generated SDK test to a Gradle project: {file.relative_to(ROOT)}")


def collect_generated_test_metadata(fixtures: list[dict[str, Any]]) -> list[dict[str, Any]]:
    fixture_by_path = {record["source"]: record for record in fixtures}
    project_dirs = gradle_project_directories()
    generated_files = set(ROOT.glob("**/tests-gen/**/*.java"))
    generated_files.update(ROOT.glob("**/tests-gen/**/*.kt"))
    generated_files.update(ROOT.glob("**/build/generated/**/tests-gen/**/*.java"))
    generated_files.update(ROOT.glob("**/build/generated/**/tests-gen/**/*.kt"))
    generated_tests: list[dict[str, Any]] = []
    for generated_file in sorted(generated_files):
        if any(part in {".gradle", ".git"} for part in generated_file.relative_to(ROOT).parts):
            continue
        text = generated_file.read_text(encoding="utf-8", errors="ignore")
        class_match = re.search(r"\bclass\s+(\w+)", text)
        generated_class = class_match.group(1) if class_match else generated_file.stem
        class_metadata = None
        if class_match:
            class_metadata_match = GENERATED_METADATA.search(text[:class_match.start()])
            if class_metadata_match:
                class_metadata = class_metadata_match.group(1).replace("\\", "/")
        generated_project = gradle_project_for_generated(generated_file, project_dirs)
        lines = text.splitlines()
        for line_number, line in enumerate(lines):
            metadata_match = GENERATED_METADATA.search(line)
            if not metadata_match:
                continue
            data_path = metadata_match.group(1).replace("\\", "/").lstrip("./")
            method_body = "\n".join(lines[line_number + 1:line_number + 12])
            run_test_match = re.search(r'\brunTest\(\s*"([^"]+)"', method_body)
            if run_test_match and "testData/" in run_test_match.group(1):
                full_data_path = run_test_match.group(1).replace("\\", "/").lstrip("./")
            else:
                full_data_path = (
                    data_path
                    if "testData/" in data_path or not class_metadata
                    else "/".join((class_metadata.strip("/"), data_path.strip("/")))
                )
            data_suffix = full_data_path.split("testData/", 1)[-1]
            record = fixture_by_path.get(full_data_path)
            if record is None:
                candidates = []
                for fixture in fixtures:
                    if fixture["gradle_project"] != generated_project:
                        continue
                    fixture_suffix = fixture["source"].split("testData/", 1)[-1]
                    if (
                        fixture_suffix == data_suffix
                        or fixture_suffix.endswith("/" + data_suffix)
                        or data_suffix.endswith("/" + fixture_suffix)
                    ):
                        candidates.append(fixture)
                record = candidates[0] if len(candidates) == 1 else None
            if record is None:
                continue
            annotation_start = line_number
            while annotation_start > 0 and lines[annotation_start - 1].strip().startswith("@"):
                annotation_start -= 1
            annotation_end = line_number + 1
            while annotation_end < len(lines) and lines[annotation_end].strip().startswith("@"):
                annotation_end += 1
            annotation_lines = "\n".join(lines[annotation_start:annotation_end])
            if not re.search(r"@Test(?:\s|$)", annotation_lines):
                continue
            method_match = re.search(r"\b(?:void|fun)\s+(\w+)\s*\(", method_body)
            if not method_match:
                continue
            tags = set(GENERATED_TAG.findall(annotation_lines))
            required_tags = {"sdkRequired", f"sdkSuite-{record['suite_id']}"}
            if record["sdk_compatibility"]:
                required_tags.add("sdkCompatibility")
            if record["real_project"]:
                required_tags.add("realProject")
            if record["pinned_sdk"]:
                required_tags.update({"sdkPinned", f"sdkPinned-{record['pinned_sdk'].replace('.', '_')}"})
            if not required_tags.issubset(tags):
                raise MatrixError(
                    f"{generated_file}:{line_number + 1}: generated test for {record['source']} "
                    f"is missing SDK tags {sorted(required_tags - tags)}"
                )
            generated_tests.append({
                "test_id": f"{generated_class}#{method_match.group(1)}",
                "generated_source": generated_file.relative_to(ROOT).as_posix(),
                "fixture": record["source"],
                "suite_id": record["suite_id"],
                "components": record["components"],
                "tags": sorted(tags),
            })
    return generated_tests


def collect_direct_fixture_tests(
    fixtures: list[dict[str, Any]], direct_tests: list[dict[str, Any]]
) -> list[dict[str, Any]]:
    fixture_by_path = {record["source"]: record for record in fixtures}
    direct_fixture_tests: list[dict[str, Any]] = []
    fixture_owners: dict[str, str] = {}

    for test in direct_tests:
        if test["metadata_scope"] != "method" or "#" not in test["test_id"]:
            continue
        class_name, method_name = test["test_id"].split("#", 1)
        source = ROOT / test["source"]
        text = source.read_text(encoding="utf-8", errors="ignore")
        class_match = re.search(
            rf"\bclass\s+{re.escape(class_name)}\b(?P<header>[^{{}}]*)\{{",
            text,
            re.DOTALL,
        )
        if not class_match:
            continue
        test_data_match = re.search(r'"([^"\n]*testData/[^"\n]*)"', class_match.group("header"))
        if not test_data_match:
            continue
        test_data_root = test_data_match.group(1).replace("\\", "/").strip("/")
        fixture_path = f"{test_data_root}/{method_name}.cj"
        fixture = fixture_by_path.get(fixture_path)
        if fixture is None:
            continue

        if fixture["suite_id"] != test["suite_id"]:
            raise MatrixError(
                f"{source}: {test['test_id']} is mapped to {fixture_path}, but its SDK suite "
                f"'{test['suite_id']}' does not match fixture suite '{fixture['suite_id']}'"
            )
        if set(fixture["components"]) != set(test["components"]):
            raise MatrixError(
                f"{source}: {test['test_id']} SDK components {test['components']} do not match "
                f"fixture {fixture_path} components {fixture['components']}"
            )
        for metadata_field, fixture_field in (
            ("sdk_required", "sdk_required"),
            ("sdk_compatibility", "sdk_compatibility"),
            ("real_project", "real_project"),
            ("pinned_sdk", "pinned_sdk"),
        ):
            if test[metadata_field] != fixture[fixture_field]:
                raise MatrixError(
                    f"{source}: {test['test_id']} {metadata_field}={test[metadata_field]!r} "
                    f"does not match fixture {fixture_path} {fixture_field}={fixture[fixture_field]!r}"
                )

        previous_owner = fixture_owners.get(fixture_path)
        if previous_owner and previous_owner != test["test_id"]:
            raise MatrixError(
                f"SDK fixture {fixture_path} is mapped to multiple direct tests: "
                f"{previous_owner}, {test['test_id']}"
            )
        fixture_owners[fixture_path] = test["test_id"]
        tags = {"sdkRequired", f"sdkSuite-{test['suite_id']}"} if test["sdk_required"] else set()
        if test["sdk_compatibility"]:
            tags.add("sdkCompatibility")
        if test["real_project"]:
            tags.add("realProject")
        if test["pinned_sdk"]:
            tags.update({"sdkPinned", f"sdkPinned-{test['pinned_sdk'].replace('.', '_')}"})
        direct_fixture_tests.append({
            "test_id": test["test_id"],
            "direct_source": test["source"],
            "fixture": fixture_path,
            "suite_id": test["suite_id"],
            "components": test["components"],
            "tags": sorted(tags),
        })
    return direct_fixture_tests


def collect_fixture_metadata(suite_by_id: dict[str, dict[str, Any]]) -> list[dict[str, Any]]:
    fixtures: list[dict[str, Any]] = []
    project_dirs = gradle_project_directories()
    for file in ROOT.glob("**/testData/**/*.cj"):
        if any(part in {"build", ".gradle", ".git"} for part in file.relative_to(ROOT).parts):
            continue
        suite_id, tags, components, rules = load_metadata(file, suite_by_id)
        if suite_id:
            fixtures.append({
                "test_id": file.stem,
                "source": file.relative_to(ROOT).as_posix(),
                "gradle_project": gradle_project_for(file, project_dirs),
                "suite_id": suite_id,
                "components": sorted(components),
                "sdk_required": "sdkRequired" in tags,
                "sdk_compatibility": "sdkCompatibility" in tags,
                "real_project": "realProject" in tags,
                "pinned_sdk": next(iter(re.findall(r"(?m)^\s*//\s*TEST_PINNED_SDK:\s*(.*?)\s*$", file.read_text(encoding="utf-8"))), None),
                "version_rules": [rule.__dict__ for rule in rules],
            })
    return fixtures


def resolve_inventory(manifest: dict[str, Any], registry: dict[str, Any], require_test_ids: bool = False) -> dict[str, Any]:
    suites = registry.get("suites", [])
    suite_by_id = {suite["id"]: suite for suite in suites}
    fixtures = collect_fixture_metadata(suite_by_id)
    direct_tests = load_direct_metadata(suite_by_id)
    generated_tests = collect_generated_test_metadata(fixtures)
    direct_fixture_tests = collect_direct_fixture_tests(fixtures, direct_tests)
    classified_fixtures = {
        test["fixture"] for test in generated_tests + direct_fixture_tests
    }
    missing_test_ids = sorted(
        record["source"] for record in fixtures
        if record["sdk_required"] and record["source"] not in classified_fixtures
    )
    if require_test_ids and missing_test_ids:
        raise MatrixError(
            "SDK fixtures have no matching generated or direct test ID: " + ", ".join(missing_test_ids)
        )
    metadata_sources = {record["source"] for record in fixtures + direct_tests}
    sdk_use = re.compile(
        r"CANGJIE_(?:CJD_SDK_DIR|MODULES_113|100_MODULES)|"
        r"System\.getenv\(\"CANGJIE_HOME\"\)|"
        r"CangjieSdkFixture\.require|SdkToolchainIdentity\.resolve|CjcProcessRunner\.findCjcPath"
    )
    unclassified: list[str] = []
    for file in list(ROOT.glob("**/test/**/*.kt")) + list(ROOT.glob("**/tests/**/*.kt")):
        if "testFixtures" in file.relative_to(ROOT).parts or any(part in {"build", ".gradle", ".git"} for part in file.relative_to(ROOT).parts):
            continue
        text = file.read_text(encoding="utf-8", errors="ignore")
        if "@Disabled" in text:
            continue
        if sdk_use.search(text) and file.relative_to(ROOT).as_posix() not in metadata_sources:
            unclassified.append(file.relative_to(ROOT).as_posix())
    if unclassified:
        raise MatrixError("unclassified SDK test access: " + ", ".join(sorted(unclassified)))
    unclassified_binary_fixtures = []
    for file in ROOT.glob("**/testData/**/*.cj"):
        if any(part in {"build", ".gradle", ".git"} for part in file.relative_to(ROOT).parts):
            continue
        text = file.read_text(encoding="utf-8", errors="ignore")
        if re.search(r"(?m)^\s*//\s*MODULE_KIND:\s*LibraryBinaryDecompiled\s*$", text):
            if file.relative_to(ROOT).as_posix() not in {fixture["source"] for fixture in fixtures}:
                unclassified_binary_fixtures.append(file.relative_to(ROOT).as_posix())
    if unclassified_binary_fixtures:
        raise MatrixError(
            "LibraryBinaryDecompiled fixtures must declare SDK compatibility metadata: "
            + ", ".join(sorted(unclassified_binary_fixtures))
        )
    return {
        "schemaVersion": 1,
        "supportedSdkVersions": [entry["version"] for entry in validate_manifest(manifest)],
        "suites": suites,
        "fixtures": fixtures,
        "generatedTests": generated_tests,
        "directTests": direct_tests,
        "directFixtureTests": direct_fixture_tests,
    }


def validate_manifest(manifest: dict[str, Any]) -> list[dict[str, Any]]:
    versions = manifest.get("supportedSdks", [])
    seen: set[str] = set()
    for sdk in versions:
        release = sdk.get("version", "")
        version_tuple(release)
        version_tuple(sdk.get("cjcVersion", ""))
        if release in seen:
            raise MatrixError(f"duplicate supported SDK release '{release}'")
        seen.add(release)
        if not re.fullmatch(r"[0-9a-f]{64}", sdk.get("sha256", "")):
            raise MatrixError(f"SDK {release}: invalid pinned SHA-256")
        for required in ("package", "url", "archiveType", "components"):
            if required not in sdk:
                raise MatrixError(f"SDK {release}: manifest entry is missing '{required}'")

    supported_by_version = {sdk["version"]: sdk for sdk in versions}
    pinned_seen: set[str] = set()
    for entry in manifest.get("pinnedRegressions", []):
        release = entry.get("version", "")
        version_tuple(release)
        version_tuple(entry.get("cjcVersion", ""))
        if release in pinned_seen:
            raise MatrixError(f"duplicate pinned SDK release '{release}'")
        pinned_seen.add(release)
        if not re.fullmatch(r"[0-9a-f]{64}", entry.get("sha256", "")):
            raise MatrixError(f"Pinned SDK {release}: invalid pinned SHA-256")
        for required in ("package", "url", "archiveType", "components"):
            if required not in entry:
                raise MatrixError(f"Pinned SDK {release}: manifest entry is missing '{required}'")
        supported = supported_by_version.get(release)
        if supported and entry["package"] == supported["package"] and entry["sha256"] == supported["sha256"]:
            for field in ("cjcVersion", "archiveType", "url", "components"):
                if entry[field] != supported[field]:
                    raise MatrixError(
                        f"Pinned SDK {release}: {field} must match the full package capability record "
                        "for the same archive in supportedSdks"
                    )
    return sorted(versions, key=lambda sdk: version_tuple(sdk["version"]))


def axis_version(sdk: dict[str, Any], axis: str) -> tuple[int, int, int]:
    return version_tuple(sdk["version"] if axis == "SDK_VERSION" else sdk["cjcVersion"])


def select_pr_versions(
    candidates: list[dict[str, Any]], rules: list[Rule], suite_id: str
) -> list[dict[str, Any]]:
    if not candidates:
        raise MatrixError(f"suite '{suite_id}' has no supported SDK matching required components")
    selected: dict[str, dict[str, Any]] = {
        candidates[0]["version"]: candidates[0],
        candidates[-1]["version"]: candidates[-1],
    }
    for rule in rules:
        for boundary in {value for value in (rule.lower, rule.upper) if value is not None}:
            boundary_tuple = version_tuple(boundary)
            ordered = sorted(candidates, key=lambda sdk: axis_version(sdk, rule.axis))
            below = [sdk for sdk in ordered if axis_version(sdk, rule.axis) < boundary_tuple]
            above = [sdk for sdk in ordered if axis_version(sdk, rule.axis) >= boundary_tuple]
            if not below or not above:
                side = "below" if not below else "at/above"
                raise MatrixError(
                    f"{rule.file}: suite '{suite_id}' cannot cover {rule.axis} boundary {boundary}; "
                    f"no supported SDK is {side} the boundary"
                )
            selected[below[-1]["version"]] = below[-1]
            selected[above[0]["version"]] = above[0]
            if rule.operator == "=" and axis_version(above[0], rule.axis) != boundary_tuple:
                exact = [sdk for sdk in ordered if axis_version(sdk, rule.axis) == boundary_tuple]
                if not exact:
                    raise MatrixError(f"{rule.file}: no supported SDK exactly matches {rule.axis}={boundary}")
                for sdk in exact:
                    selected[sdk["version"]] = sdk
            if rule.operator in {"=", ">", "<="}:
                after = [sdk for sdk in ordered if axis_version(sdk, rule.axis) > boundary_tuple]
                if after:
                    selected[after[0]["version"]] = after[0]
    return sorted(selected.values(), key=lambda sdk: version_tuple(sdk["version"]))


def matrix_entry(suite: dict[str, Any], sdk: dict[str, Any]) -> dict[str, Any]:
    return {
        "execute": True,
        "suite_id": suite["id"],
        "gradle_task": suite["gradleTask"],
        "sdk_version": sdk["version"],
        "cjc_version": sdk["cjcVersion"],
        "sdk_package": sdk["package"],
        "archive_type": sdk["archiveType"],
        "archive_url": sdk["url"],
        "sha256": sdk["sha256"],
        "components": ",".join(sdk["components"]),
        "required_components": ",".join(suite["components"]),
        "timeout_minutes": suite["timeoutMinutes"],
        "artifact": f"{suite['artifact']}-{sdk['version']}",
    }


def resolve_compatibility(args: argparse.Namespace, manifest: dict[str, Any], registry: dict[str, Any]) -> list[dict[str, Any]]:
    sdks = validate_manifest(manifest)
    suites = registry.get("suites", [])
    suite_by_id = {suite["id"]: suite for suite in suites}
    if len(suite_by_id) != len(suites):
        raise MatrixError("duplicate suite id in sdk-test-suites.yml")
    direct_tests = load_direct_metadata(suite_by_id)
    fixtures = collect_fixture_metadata(suite_by_id)

    selected_suites = suites
    if args.suite:
        if args.suite not in suite_by_id:
            raise MatrixError(f"unknown suite '{args.suite}'")
        selected_suites = [suite_by_id[args.suite]]
    elif args.workflow == "main":
        selected_suites = [suite for suite in suites if "pull_request" in suite["triggers"]]
    elif args.workflow == "real-project":
        selected_suites = [suite for suite in suites if suite["id"] == "real-project"]

    matrix: list[dict[str, Any]] = []
    for suite in selected_suites:
        if args.profile not in suite["profiles"]:
            continue
        suite_id = suite["id"]
        project_paths = sorted({
            record["gradle_project"]
            for record in fixtures + direct_tests
            if record["suite_id"] == suite_id and record["sdk_compatibility"]
        })
        if not project_paths:
            raise MatrixError(f"suite '{suite_id}' has no sdkCompatibility test metadata")
        candidates = [
            sdk for sdk in sdks
            if manifest.get("platform") == "linux-x64" and set(suite["components"]).issubset(sdk["components"])
        ]
        rules: list[Rule] = []
        suite_fixtures = [fixture for fixture in fixtures if fixture["suite_id"] == suite_id]
        rules.extend(rule for fixture in suite_fixtures for rule in fixture["version_rules"])
        # Reconstruct compact Rule values from the fixture inventory for PR boundary selection.
        rules = [Rule(**rule) if isinstance(rule, dict) else rule for rule in rules]
        if not candidates and suite.get("allowNoCompatibleSdk") is True and not rules:
            matrix.append({
                "execute": False,
                "skip_reason": "No supported SDK archive currently provides the required components.",
                "suite_id": suite_id,
                "gradle_task": suite["gradleTask"],
                "required_components": ",".join(suite["components"]),
                "gradle_projects": ",".join(project_paths),
                "timeout_minutes": 5,
                "artifact": f"{suite['artifact']}-unavailable",
            })
            continue
        sdk_set = sdks if args.profile in {"nightly", "release"} else select_pr_versions(candidates, rules, suite_id)
        sdk_set = [sdk for sdk in sdk_set if sdk in candidates]
        if not sdk_set:
            raise MatrixError(f"suite '{suite_id}' has no SDK selected for profile '{args.profile}'")
        project_ids = suite.get("projectIds", [""])
        if args.project_id:
            if args.project_id not in project_ids:
                raise MatrixError(f"project id '{args.project_id}' is not registered for suite '{suite_id}'")
            project_ids = [args.project_id]
        for sdk in sdk_set:
            for project_id in project_ids:
                entry = matrix_entry(suite, sdk)
                entry["gradle_projects"] = ",".join(project_paths)
                if project_id:
                    entry["project_id"] = project_id
                    entry["artifact"] = f"{entry['artifact']}-{project_id}"
                matrix.append(entry)
    if not matrix:
        raise MatrixError(f"no SDK test matrix entries resolved for profile '{args.profile}'")
    return matrix


def resolve_pinned(manifest: dict[str, Any], registry: dict[str, Any], version: str | None) -> list[dict[str, Any]]:
    pinned = manifest.get("pinnedRegressions", [])
    if version:
        pinned = [entry for entry in pinned if entry["version"] == version]
        if not pinned:
            raise MatrixError(f"SDK {version} is not registered under pinnedRegressions")
    suite_by_id = {suite["id"]: suite for suite in registry.get("suites", [])}
    direct_tests = load_direct_metadata(suite_by_id)
    rows: list[dict[str, Any]] = []
    for entry in pinned:
        tests = [test for test in direct_tests if test["pinned_sdk"] == entry["version"]]
        if not tests:
            raise MatrixError(f"pinned SDK {entry['version']} has no @SdkTestMetadata tests")
        required_components = sorted({component for test in tests for component in test["components"]})
        missing_components = set(required_components) - set(entry["components"])
        if missing_components:
            raise MatrixError(
                f"Pinned SDK {entry['version']} does not declare test-required components "
                f"{sorted(missing_components)}"
            )
        rows.append({
            "suite_id": f"pinned-{entry['version']}",
            "gradle_task": "pinnedSdkTest",
            "sdk_version": entry["version"],
            "cjc_version": entry["cjcVersion"],
            "sdk_package": entry["package"],
            "archive_type": entry["archiveType"],
            "archive_url": entry["url"],
            "sha256": entry["sha256"],
            "components": ",".join(entry["components"]),
            "required_components": ",".join(required_components),
            "gradle_projects": ",".join(sorted({test["gradle_project"] for test in tests})),
            "timeout_minutes": 45,
            "artifact": f"sdk-pinned-{entry['version']}",
        })
    return rows


def resolve_sdk_required(manifest: dict[str, Any], registry: dict[str, Any]) -> list[dict[str, Any]]:
    """Run SDK-dependent, non-compatibility tests once on the newest capable SDK."""
    sdks = validate_manifest(manifest)
    suite_by_id = {suite["id"]: suite for suite in registry.get("suites", [])}
    fixtures = collect_fixture_metadata(suite_by_id)
    direct_tests = load_direct_metadata(suite_by_id)
    eligible = [
        test for test in fixtures + direct_tests
        if test["sdk_required"]
        and not test["sdk_compatibility"]
        and not test["real_project"]
        and not test["pinned_sdk"]
    ]
    rows: list[dict[str, Any]] = []
    for suite_id in sorted({test["suite_id"] for test in eligible}):
        suite = suite_by_id[suite_id]
        tests = [test for test in eligible if test["suite_id"] == suite_id]
        required_components = sorted({component for test in tests for component in test["components"]})
        candidates = [
            sdk for sdk in sdks
            if manifest.get("platform") == "linux-x64"
            and set(required_components).issubset(sdk["components"])
        ]
        if not candidates:
            raise MatrixError(
                f"suite '{suite_id}' SDK-required tests need components {required_components}, "
                "but no supported SDK provides them"
            )
        sdk = candidates[-1]
        entry = matrix_entry(suite, sdk)
        entry["gradle_task"] = suite.get("sdkRequiredTask", "sdkRequiredTest")
        entry["required_components"] = ",".join(required_components)
        entry["gradle_projects"] = ",".join(sorted({test["gradle_project"] for test in tests}))
        entry["artifact"] = f"sdk-required-{suite_id}-{sdk['version']}"
        rows.append(entry)
    return rows


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--profile", choices=("pr", "nightly", "release"), default="pr")
    parser.add_argument("--workflow", choices=("main", "real-project"), default="main")
    parser.add_argument("--suite")
    parser.add_argument("--project-id")
    parser.add_argument("--pinned", action="store_true")
    parser.add_argument("--pinned-version")
    parser.add_argument("--sdk-required", action="store_true")
    parser.add_argument("--inventory", action="store_true")
    parser.add_argument("--require-test-ids", action="store_true")
    parser.add_argument("--inventory-output", default="build/reports/sdk-test-inventory.json")
    parser.add_argument("--github-output")
    parser.add_argument("--output-key", default="matrix_json")
    args = parser.parse_args()

    try:
        manifest = json.loads(MANIFEST.read_text(encoding="utf-8"))
        registry = json.loads(SUITES.read_text(encoding="utf-8"))
        if args.inventory:
            inventory = resolve_inventory(manifest, registry, args.require_test_ids)
            inventory_path = ROOT / args.inventory_output
            inventory_path.parent.mkdir(parents=True, exist_ok=True)
            inventory_path.write_text(json.dumps(inventory, indent=2) + "\n", encoding="utf-8")
            print(
                f"SDK inventory: {len(inventory['fixtures'])} fixture(s), "
                f"{len(inventory['generatedTests'])} generated test(s), "
                f"{len(inventory['directFixtureTests'])} direct fixture test(s), "
                f"{len(inventory['directTests'])} direct metadata declaration(s) -> {inventory_path}"
            )
            return 0
        if args.sdk_required:
            matrix = resolve_sdk_required(manifest, registry)
            if not matrix:
                matrix = [{"execute": False}]
            else:
                for entry in matrix:
                    entry["execute"] = True
        elif args.pinned:
            matrix = resolve_pinned(manifest, registry, args.pinned_version)
        else:
            matrix = resolve_compatibility(args, manifest, registry)
        rendered = json.dumps({"include": matrix}, separators=(",", ":"))
        print(rendered)
        if args.github_output:
            with open(args.github_output, "a", encoding="utf-8") as output:
                output.write(f"{args.output_key}={rendered}\n")
        return 0
    except (OSError, json.JSONDecodeError, MatrixError) as failure:
        print(f"SDK test matrix resolution failed: {failure}", file=sys.stderr)
        return 1


if __name__ == "__main__":
    raise SystemExit(main())
