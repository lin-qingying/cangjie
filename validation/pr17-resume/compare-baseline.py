"""以原 XML 完整 class/name 对照失败；保留重复执行，不以同 key 推断相同根因。"""
from collections import Counter, defaultdict
import json
from pathlib import Path
import sys
import xml.etree.ElementTree as ET
import zipfile


main_zip, current_json, historical_json, output_json = map(Path, sys.argv[1:])
baseline = defaultdict(list)
unkeyed = []
with zipfile.ZipFile(main_zip) as archive:
    for name in archive.namelist():
        if not name.endswith('.xml'):
            continue
        for ordinal, case in enumerate(ET.fromstring(archive.read(name)).iter('testcase')):
            bad = case.find('failure')
            if bad is None:
                bad = case.find('error')
            key = (case.get('classname'), case.get('name'))
            execution = {
                'report': name, 'ordinal': ordinal, 'seconds': case.get('time'),
                'status': 'failed' if bad is not None else 'skipped' if case.find('skipped') is not None else 'passed',
                'failure': None if bad is None else ''.join(bad.itertext()),
            }
            if all(key):
                baseline[key].append(execution)
            else:
                unkeyed.append({'class': key[0], 'name': key[1], **execution})
historical = defaultdict(list)
for window, value in json.loads(historical_json.read_text(encoding='utf-8-sig')).items():
    for case in value.get('failures', []):
        historical[(case['class'], case['name'])].append({'window': window, **case})
current = json.loads(current_json.read_text(encoding='utf-8-sig'))
observations = []
for ordinal, case in enumerate(current['cases']):
    if case['status'] != 'failed':
        continue
    key = (case['class'], case['name'])
    executions = baseline.get(key, [])
    statuses = set(c['status'] for c in executions)
    classification = ('not_covered' if not statuses else 'mixed_baseline_statuses' if len(statuses) != 1 else
                      'same_key_' + next(iter(statuses)))
    observations.append({'currentOrdinal': ordinal, 'current': case,
                         'mainClassification': classification, 'mainExecutions': executions,
                         'historicalObservedFailures': historical.get(key, [])})
report = {'currentSha': current['sha'], 'currentExitCode': current['exitCode'],
          'currentCounts': current['counts'], 'currentInputDrift': current['inputDrift'],
          'baselineZip': str(main_zip), 'currentResults': str(current_json),
          'historicalFailures': str(historical_json),
          'baselineExecutionCount': sum(map(len, baseline.values())) + len(unkeyed), 'baselineKeyCount': len(baseline),
          'baselineUnkeyedExecutions': unkeyed,
          'failedObservationsByMain': dict(Counter(c['mainClassification'] for c in observations)),
          'failedObservations': observations,
          'interpretation': '同 key 失败不证明同根因；同 key 通过需检查集成变化；未覆盖不能归为历史或集成。R41/R42文件仅存已观察失败，缺 key不代表通过。'}
output_json.write_text(json.dumps(report, indent=2, ensure_ascii=False) + '\n', encoding='utf-8')
print(json.dumps({k: v for k, v in report.items() if k != 'failedObservations'}, ensure_ascii=False))
