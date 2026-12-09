"""封存无存活 runner、无终态 ledger 的旧窗口；不推断结束时间或退出码。"""
import argparse
from collections import Counter
import datetime
import hashlib
import json
from pathlib import Path
import tarfile
import xml.etree.ElementTree as ET

parser = argparse.ArgumentParser(description=__doc__)
parser.add_argument('root', type=Path)
parser.add_argument('window')
parser.add_argument('output', type=Path)
args = parser.parse_args()
root = args.root.resolve()
window = root / 'build/pr17-resume' / args.window
assert not (window / 'results.json').exists(), '已有终态的窗口不按中断窗口归档'
meta = json.loads((window / 'environment.json').read_text(encoding='utf-8'))
start = datetime.datetime.fromisoformat(meta['start']).timestamp()
inputs = json.loads((window / 'inputs-before.json').read_text(encoding='utf-8'))
drift = [path for path, digest in inputs.items() if not (root / path).is_file() or
         hashlib.sha256((root / path).read_bytes()).hexdigest() != digest]
assert not drift, f'旧受测输入已改变，不能将现有 XML 归入旧窗口: {drift}'
out = args.output.resolve()
out.mkdir(parents=True, exist_ok=False)
cases = []
reports = []
unparsed_reports = []
for file in root.glob('**/build/test-results/**/*.xml'):
    if window in file.parents or out in file.parents or file.stat().st_mtime < start:
        continue
    reports.append(file)
    # 中断时可能留下零字节或未闭合 XML；保存原文件及解析失败，不伪造 testcase 终态。
    try:
        report = ET.parse(file).getroot()
    except ET.ParseError as error:
        data = file.read_bytes()
        unparsed_reports.append({'report': str(file.relative_to(root)), 'bytes': len(data),
                                 'sha256': hashlib.sha256(data).hexdigest(), 'error': str(error)})
        continue
    for case in report.iter('testcase'):
        bad = case.find('failure')
        if bad is None:
            bad = case.find('error')
        cases.append({'class': case.get('classname'), 'name': case.get('name'),
                      'status': 'failed' if bad is not None else 'skipped' if case.find('skipped') is not None else 'passed',
                      'report': str(file.relative_to(root)),
                      'failure': None if bad is None else ''.join(bad.itertext())})
result = {'sha': meta['sha'], 'complete': False, 'exitCode': None, 'end': None,
          'observationUtc': datetime.datetime.now(datetime.timezone.utc).isoformat(),
          'reason': '接续检查时 runner/Gradle 已不存在，原窗口没有终态；仅封存尚未改变的输入和已生成报告',
          'inputDrift': drift, 'counts': dict(Counter(c['status'] for c in cases)),
          'reportCount': len(reports), 'unparsedReports': unparsed_reports,
          'archiveToolSha256': hashlib.sha256(Path(__file__).read_bytes()).hexdigest(), 'cases': cases}
(out / 'results.json').write_text(json.dumps(result, ensure_ascii=False, indent=2), encoding='utf-8')
archive = out / 'evidence.tar.gz'
with tarfile.open(archive, 'w:gz') as bundle:
    bundle.add(window, arcname=str(window.relative_to(root)))
    for file in reports:
        bundle.add(file, arcname=str(file.relative_to(root)))
    bundle.add(out / 'results.json', arcname='recovered-results.json')
    bundle.add(Path(__file__), arcname='archive-interrupted.py')
digest = hashlib.sha256(archive.read_bytes()).hexdigest()
(out / 'sha256.json').write_text(json.dumps({'evidence.tar.gz': digest}, indent=2), encoding='utf-8')
print(json.dumps({k: v for k, v in result.items() if k != 'cases'}, ensure_ascii=False), flush=True)
print(digest, flush=True)
