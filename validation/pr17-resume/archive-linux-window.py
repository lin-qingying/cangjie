"""校验已结束窗口的原 XML 计数并封存命令、环境、输入指纹和原始 Gradle 流。"""
import argparse
from collections import Counter
import hashlib
import json
from pathlib import Path
import tarfile
import xml.etree.ElementTree as ET


def read_json(path):
    return json.loads(path.read_text(encoding='utf-8'))


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('window')
    parser.add_argument('output', type=Path)
    parser.add_argument('--expected-sha', required=True)
    args = parser.parse_args()
    if Path(args.window).name != args.window or args.window in {'.', '..'}:
        raise ValueError('A window name must be one directory component')
    window = Path.cwd() / 'build' / 'pr17-resume' / args.window
    results = read_json(window / 'results.json')
    environment = read_json(window / 'environment.json')
    if results['sha'] != args.expected_sha or environment['sha'] != args.expected_sha:
        raise ValueError('The recorded test SHA differs from the requested evidence SHA')
    # 不用当前 checkout 的新 XML 替代窗口结束时已经复制的原报告。
    counts = Counter()
    executions = Counter()
    reports = sorted((window / 'xml').rglob('*.xml'))
    for report in reports:
        for case in ET.parse(report).getroot().iter('testcase'):
            failed = case.find('failure') is not None or case.find('error') is not None
            status = 'failed' if failed else 'skipped' if case.find('skipped') is not None else 'passed'
            counts[status] += 1
            bad = case.find('failure')
            if bad is None:
                bad = case.find('error')
            failure = None if bad is None else ''.join(bad.itertext())
            executions[(case.get('classname'), case.get('name'), status,
                        str(report.relative_to(window / 'xml')), failure)] += 1
    observed = {status: counts[status] for status in ('passed', 'failed', 'skipped')}
    if observed != results['counts']:
        raise ValueError(f'Archived XML counts differ from the recorded result: {observed}')
    if len(results['cases']) != sum(observed.values()):
        raise ValueError('The testcase ledger does not cover the complete recorded XML inventory')
    ledger = Counter((case['class'], case['name'], case['status'], case['report'], case['failure'])
                     for case in results['cases'])
    if ledger != executions:
        raise ValueError('The testcase ledger differs from the original XML identities or failures')
    required = ['environment.json', 'inputs-before.json', 'gradle.log', 'results.json']
    files = [window / name for name in required] + reports
    hashes = {}
    for path in files:
        data = path.read_bytes()
        hashes[str(path.relative_to(window))] = {'bytes': len(data), 'sha256': hashlib.sha256(data).hexdigest()}
    args.output.mkdir(parents=True, exist_ok=True)
    archive_path = args.output / f'{args.window}-evidence.tar.gz'
    destinations = [archive_path, args.output / f'{args.window}-manifest.json',
                    args.output / f'{args.window}-results.json', args.output / f'{args.window}-environment.json']
    if any(path.exists() for path in destinations):
        raise FileExistsError('The requested archive already contains evidence for this window')
    # 封存结果不可覆盖旧证据；复验使用新的窗口名。
    with archive_path.open('xb') as output:
        with tarfile.open(fileobj=output, mode='w:gz') as archive:
            for path in files:
                archive.add(path, arcname=str(Path(args.window) / path.relative_to(window)))
    manifest = {'sha': results['sha'], 'window': args.window, 'exitCode': results['exitCode'],
                'start': environment['start'], 'end': results['end'], 'counts': observed,
                'reportCount': len(reports), 'inputDrift': results['inputDrift'],
                'endSha': results.get('endSha'), 'endSourceStatus': results.get('endSourceStatus'),
                'sdkInputDrift': results.get('sdkInputDrift'), 'sdkInputsAdded': results.get('sdkInputsAdded'),
                'nativeInputDrift': results.get('nativeInputDrift'),
                'archive': str(archive_path), 'archiveSha256': hashlib.sha256(archive_path.read_bytes()).hexdigest(),
                'files': hashes}
    manifest_path = args.output / f'{args.window}-manifest.json'
    with manifest_path.open('x', encoding='utf-8') as output:
        json.dump(manifest, output, indent=2, ensure_ascii=False)
        output.write('\n')
    # 原结果和环境也直接提供给 class+testcase 比对器；缺失的旧字段保留缺失状态。
    for name in ('results.json', 'environment.json'):
        with (args.output / f'{args.window}-{name}').open('xb') as output:
            output.write((window / name).read_bytes())
    print(json.dumps({key: value for key, value in manifest.items() if key != 'files'}, ensure_ascii=False))


if __name__ == '__main__':
    main()
