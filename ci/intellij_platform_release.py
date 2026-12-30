"""IDE 完整发布集的 CI 预检与上传后验证；完成契约必须最后上传。"""
import argparse
import base64
import hashlib
import json
import os
from pathlib import Path
import urllib.error
import urllib.request
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]
GROUP_PATH = "org/cangnova/cangjie"
RELEASE_ID = "cangjie-frontend-ide-release"
ARTIFACTS = {
    "cangjie-frontend-common-for-ide", "cangjie-frontend-psi-for-ide",
    "cangjie-frontend-code-insight-for-ide", "cangjie-frontend-cfir-for-ide",
    "cangjie-frontend-analysis-api-for-ide", "cangjie-frontend-analysis-api-cfir-for-ide",
    "cangjie-frontend-analysis-api-standalone-for-ide", "cangjie-frontend-macro-for-ide",
    "cangjie-frontend-test-infrastructure", "cangjie-frontend-analysis-test-framework",
}


def properties(text):
    values = {}
    for line in text.splitlines():
        line = line.strip()
        if not line or line.startswith(("#", "!")):
            continue
        key, value = line.split("=", 1)
        if key in values:
            raise ValueError(f"重复契约字段：{key}")
        values[key] = value
    return values


def request(repository, relative, method="GET"):
    headers = {"User-Agent": "cangjie-ide-release"}
    token = os.environ.get("GITHUB_PACKAGES_TOKEN", "")
    username = os.environ.get("GITHUB_PACKAGES_USERNAME", "")
    if token:
        headers["Authorization"] = "Basic " + base64.b64encode(f"{username}:{token}".encode()).decode()
    req = urllib.request.Request(f"{repository.rstrip('/')}/{relative}", headers=headers, method=method)
    with urllib.request.urlopen(req, timeout=120) as response:
        return response.read()


def coordinate(artifact, version, extension):
    return f"{GROUP_PATH}/{artifact}/{version}/{artifact}-{version}.{extension}"


def validate_version(version, platform):
    if not version.endswith(f"-ij{platform}") or "SNAPSHOT" in version:
        raise ValueError(f"必须使用平台 {platform} 的不可变版本：{version}")


def preflight(repository, version, platform):
    validate_version(version, platform)
    conflicts = []
    for artifact in sorted(ARTIFACTS | {RELEASE_ID}):
        extensions = ("pom", "properties") if artifact == RELEASE_ID else ("pom", "jar")
        for extension in extensions:
            relative = coordinate(artifact, version, extension)
            try:
                request(repository, relative, "HEAD")
                conflicts.append(relative)
            except urllib.error.HTTPError as error:
                if error.code != 404:
                    raise
    if conflicts:
        raise ValueError("发布版本已存在或已部分上传，必须使用新版本：\n" + "\n".join(conflicts))
    print(f"不可变发布预检通过：{version}")


def verify_repository(repository, contract_file, receipt_file):
    raw = Path(contract_file).read_bytes()
    contract = properties(raw.decode("utf-8"))
    version = contract["version"]
    validate_version(version, contract["platform"])
    if contract["schemaVersion"] != "1" or set(contract["artifacts"].split(",")) != ARTIFACTS:
        raise ValueError("不完整或不支持的 IDE 发布集契约")
    ns = {"m": "http://maven.apache.org/POM/4.0.0"}
    for artifact in sorted(ARTIFACTS):
        jar = request(repository, coordinate(artifact, version, "jar"))
        if hashlib.sha256(jar).hexdigest() != contract[f"artifact.{artifact}.sha256"]:
            raise ValueError(f"远端 JAR 摘要不匹配：{artifact}")
        pom = ET.fromstring(request(repository, coordinate(artifact, version, "pom")))
        for field, expected in (("groupId", "org.cangnova.cangjie"), ("artifactId", artifact), ("version", version)):
            if pom.findtext(f"m:{field}", namespaces=ns) != expected:
                raise ValueError(f"远端 POM {field} 不匹配：{artifact}")
        for dependency in pom.findall("m:dependencies/m:dependency", ns):
            if dependency.findtext("m:groupId", namespaces=ns) == "org.cangnova.cangjie":
                if dependency.findtext("m:artifactId", namespaces=ns) not in ARTIFACTS or dependency.findtext("m:version", namespaces=ns) != version:
                    raise ValueError(f"POM 混用主仓工件：{artifact}")
    receipt = Path(receipt_file)
    receipt.parent.mkdir(parents=True, exist_ok=True)
    receipt.write_text(f"repository={repository.rstrip('/')}\ncontractSha256={hashlib.sha256(raw).hexdigest()}\n", encoding="utf-8")
    print(f"远端全部 JAR/POM 验收通过：{version}；可以发布完成契约")


def matrix():
    toolchain = properties((ROOT / "gradle/intellij-platforms/toolchain.properties").read_text(encoding="utf-8"))
    catalog = (ROOT / "gradle/libs.versions.toml").read_text(encoding="utf-8")
    compiler_line = f'kotlin = "{toolchain["kotlinCompiler"]}"'
    if compiler_line not in catalog.splitlines():
        raise ValueError("普通构建与 IntelliJ 平台构建必须使用统一 Kotlin 编译器")
    profiles = []
    for profile in sorted((ROOT / "gradle/intellij-platforms").glob("[0-9][0-9][0-9].properties")):
        values = properties(profile.read_text(encoding="utf-8"))
        profiles.append({"platform": values["branch"], "sdk": values["sdk"], "jdk": values.get("buildJdk", toolchain["buildJdk"])})
    if {profile["platform"] for profile in profiles} != {"261", "262", "263"}:
        raise ValueError("修改平台注册表必须同时更新主仓与宿主支持矩阵")
    print(json.dumps({"include": profiles}, separators=(",", ":")))


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    commands = parser.add_subparsers(dest="command", required=True)
    commands.add_parser("matrix")
    check = commands.add_parser("preflight")
    check.add_argument("--repository", required=True)
    check.add_argument("--version", required=True)
    check.add_argument("--platform", required=True)
    verify = commands.add_parser("verify-repository")
    verify.add_argument("--repository", required=True)
    verify.add_argument("--contract", required=True)
    verify.add_argument("--receipt", required=True)
    args = parser.parse_args()
    if args.command == "matrix":
        matrix()
    elif args.command == "preflight":
        preflight(args.repository, args.version, args.platform)
    else:
        verify_repository(args.repository, args.contract, args.receipt)


if __name__ == "__main__":
    main()
