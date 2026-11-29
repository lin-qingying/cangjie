"""比较独立窗口的原 XML 耗时；Gradle 编译时间与实际 testcase 时间分别保留。"""
import json
from pathlib import Path
import re
import sys
import xml.etree.ElementTree as ET


def window(path):
    root = Path(path)
    environment = json.loads((root / 'environment.json').read_text(encoding='utf-8'))
    results = json.loads((root / 'results.json').read_text(encoding='utf-8'))
    cases = []
    for file in sorted((root / 'xml').rglob('*.xml')):
        for ordinal, case in enumerate(ET.parse(file).getroot().iter('testcase')):
            failure = case.find('failure')
            error = case.find('error')
            bad = failure if failure is not None else error
            cases.append({
                'class': case.get('classname'), 'name': case.get('name'),
                'ordinal': ordinal, 'report': str(file.relative_to(root)),
                'seconds': case.get('time'),
                'status': 'failed' if bad is not None else 'skipped' if case.find('skipped') is not None else 'passed',
                'failureType': None if bad is None else bad.get('type'),
                'failureMessage': None if bad is None else bad.get('message'),
            })
    log = (root / 'gradle.log').read_text(encoding='utf-8', errors='replace')
    return {
        'sha': results['sha'], 'start': environment['start'], 'end': results['end'],
        'command': environment['command'], 'inputDrift': results['inputDrift'],
        'counts': results['counts'], 'exitCode': results['exitCode'],
        'buildOutcome': re.findall(r'BUILD (?:SUCCESSFUL|FAILED) in [^\n]+', log),
        'jdk': environment['jdk'], 'gradle': environment['gradle'],
        'sdk': environment['sdk'], 'sdkCoreSha256': environment['sdkCoreSha256'],
        'cases': cases,
    }


before, after = map(window, sys.argv[1:3])
report = json.dumps({'before': before, 'after': after,
                  'sameCaseKeys': [(c['class'], c['name']) for c in before['cases']] ==
                                  [(c['class'], c['name']) for c in after['cases']],
                  'sameToolchain': all(before[key] == after[key] for key in ['jdk', 'gradle', 'sdk', 'sdkCoreSha256'])},
                 indent=2, ensure_ascii=False)
if len(sys.argv) == 4:
    Path(sys.argv[3]).write_text(report + '\n', encoding='utf-8')
else:
    print(report)
