"""为 CI 保留磁盘上真实存在的 linked Gradle 工程，归档原 IDE 配置。"""
import argparse
import hashlib
import json
from pathlib import Path
import xml.etree.ElementTree as ET


def prepare(root: Path, evidence: Path | None) -> dict:
    root = root.resolve()
    config = root / '.idea/gradle.xml'
    original = config.read_bytes()
    project = ET.fromstring(original)
    linked = project.find("component[@name='GradleSettings']/option[@name='linkedExternalProjectsSettings']")
    assert linked is not None, '缺少已登记的 Gradle 工程输入'
    kept, removed = [], []
    for settings in list(linked):
        assert settings.tag == 'GradleProjectSettings', settings.tag
        path = settings.find("option[@name='externalProjectPath']")
        assert path is not None, 'Gradle 工程没有 externalProjectPath'
        value = path.get('value')
        assert value == '$PROJECT_DIR$' or value.startswith('$PROJECT_DIR$/'), value
        directory = (root / value.removeprefix('$PROJECT_DIR$').lstrip('/')).resolve()
        assert directory.is_relative_to(root), value
        if directory.is_dir():
            kept.append(value)
        else:
            linked.remove(settings)
            removed.append(value)
    assert '$PROJECT_DIR$' in kept, '必须保留编译器主工程'
    assert (root / 'settings.gradle.kts').is_file(), '缺少主工程构建入口'
    result = {'originalSha256': hashlib.sha256(original).hexdigest(),
              'keptProjects': kept, 'absentProjects': removed, 'checkOnly': evidence is None}
    if evidence is not None:
        evidence.mkdir(parents=True, exist_ok=False)
        (evidence / 'gradle-original.xml').write_bytes(original)
        # 只改 linkedExternalProjects 输入；原检查配置、主工程模块和 composite build 保留。
        ET.indent(project, space='  ')
        updated = ET.tostring(project, encoding='utf-8', xml_declaration=True)
        config.write_bytes(updated)
        (evidence / 'gradle-prepared.xml').write_bytes(updated)
        result['preparedSha256'] = hashlib.sha256(updated).hexdigest()
        (evidence / 'selection.json').write_text(json.dumps(result, indent=2), encoding='utf-8')
    return result


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--root', type=Path, default=Path.cwd())
    parser.add_argument('--evidence-dir', type=Path)
    options = parser.parse_args()
    print(json.dumps(prepare(options.root, options.evidence_dir), indent=2))
