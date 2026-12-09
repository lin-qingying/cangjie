"""按实际 GitHub Actions run 归档原日志、原 XML 与受测提交；取消窗口保持部分结果。"""
import argparse
import hashlib
import io
import json
import os
from pathlib import Path
import re
import subprocess
import xml.etree.ElementTree as ET
import zipfile


def api(path):
    return subprocess.check_output(['gh', 'api', path])


def save_json(path, value):
    path.write_text(json.dumps(value, ensure_ascii=False, indent=2), encoding='utf-8')


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('run_id', type=int)
    parser.add_argument('output', type=Path)
    parser.add_argument('--repo', default='lin-qingying/cangjie')
    args = parser.parse_args()
    # 原测试类全限定名较长，Windows 归档保留完整原路径而不截断 report 身份。
    out = Path('\\\\?\\' + str(args.output.resolve())) if os.name == 'nt' else args.output.resolve()
    out.mkdir(parents=True, exist_ok=False)
    prefix = f'repos/{args.repo}/actions'
    run = json.loads(api(f'{prefix}/runs/{args.run_id}'))
    jobs = json.loads(api(f'{prefix}/runs/{args.run_id}/jobs?per_page=100'))
    artifacts = json.loads(api(f'{prefix}/runs/{args.run_id}/artifacts?per_page=100'))
    save_json(out / 'run.json', run)
    save_json(out / 'jobs.json', jobs)
    save_json(out / 'artifacts.json', artifacts)
    hashes = {}
    logs = []
    for job in jobs['jobs']:
        if job['status'] != 'completed':
            raise RuntimeError(f"Job {job['id']} is still running; archive only terminal jobs")
        data = api(f"{prefix}/jobs/{job['id']}/logs")
        name = f"job-{job['id']}.log"
        (out / name).write_bytes(data)
        hashes[name] = hashlib.sha256(data).hexdigest()
        logs.append(data.decode('utf-8'))
    cases = []
    windows = []
    for artifact in artifacts['artifacts']:
        if not artifact['name'].startswith('main-test-results-'):
            continue
        data = api(f"{prefix}/artifacts/{artifact['id']}/zip")
        name = f"{artifact['name']}-{artifact['id']}.zip"
        digest = hashlib.sha256(data).hexdigest()
        expected = artifact.get('digest')
        if expected and expected != f'sha256:{digest}':
            raise RuntimeError(f'Artifact digest mismatch: {name}')
        (out / name).write_bytes(data)
        hashes[name] = digest
        with zipfile.ZipFile(io.BytesIO(data)) as archive:
            for entry in archive.infolist():
                is_window_evidence = entry.filename.startswith('build/pr17-resume/')
                if entry.is_dir() or not (entry.filename.endswith('.xml') or is_window_evidence):
                    continue
                destination = out / 'xml' / artifact['name'] / entry.filename
                if not destination.resolve().is_relative_to(out.resolve()):
                    raise RuntimeError(f'Archive path escapes evidence directory: {entry.filename}')
                raw = archive.read(entry)
                destination.parent.mkdir(parents=True, exist_ok=True)
                destination.write_bytes(raw)
                hashes[str(destination.relative_to(out))] = hashlib.sha256(raw).hexdigest()
                # 定向窗口的原 XML 单独保存；它们不与后续全量 task report 重复计数。
                if is_window_evidence:
                    if entry.filename.endswith('/results.json'):
                        window = json.loads(raw)
                        if window['sha'] != run['head_sha']:
                            raise RuntimeError(f"Window SHA differs from Actions head: {entry.filename}")
                        windows.append({'artifact': artifact['name'], 'report': str(destination.relative_to(out)),
                                        **{key: window[key] for key in ('sha', 'exitCode', 'counts', 'inputDrift', 'end')}})
                    continue
                for case in ET.fromstring(raw).iter('testcase'):
                    failure = case.find('failure')
                    if failure is None:
                        failure = case.find('error')
                    status = 'failed' if failure is not None else 'skipped' if case.find('skipped') is not None else 'passed'
                    cases.append({'class': case.get('classname'), 'name': case.get('name'), 'status': status,
                                  'report': str(destination.relative_to(out)),
                                  'failure': None if failure is None else ''.join(failure.itertext())})
    lines = '\n'.join(logs).splitlines()
    result = {
        'sha': run['head_sha'], 'runId': run['id'], 'runAttempt': run['run_attempt'],
        'url': run['html_url'], 'status': run['status'], 'conclusion': run['conclusion'],
        'complete': run['status'] == 'completed' and run['conclusion'] not in ('cancelled', 'timed_out')
                    and all(job['conclusion'] not in ('cancelled', 'timed_out') for job in jobs['jobs']),
        'counts': {key: sum(case['status'] == key for case in cases) for key in ('passed', 'failed', 'skipped')},
        'compileErrors': [line for line in lines if re.search(r'\be: file:', line)],
        'failedTasks': [line for line in lines if re.search(r'> Task .* FAILED', line)],
        'termination': [line for line in lines if re.search(r'BUILD (FAILED|SUCCESSFUL)|operation was canceled|timed out', line)],
        'windows': windows,
        'cases': cases,
    }
    save_json(out / 'results.json', result)
    hashes['results.json'] = hashlib.sha256((out / 'results.json').read_bytes()).hexdigest()
    save_json(out / 'sha256.json', hashes)
    print(json.dumps({key: value for key, value in result.items() if key not in ('cases', 'compileErrors')}, indent=2))


if __name__ == '__main__':
    main()
