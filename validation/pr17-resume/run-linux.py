"""归档独立 Gradle 窗口的真实命令、受测输入、原始流和新生成的 XML。"""
import datetime
import hashlib
import json
import os
from pathlib import Path
import shutil
import subprocess
import sys
import time
import xml.etree.ElementTree as ET

name, *tasks = sys.argv[1:]
root = Path.cwd()
out = root / 'build' / 'pr17-resume' / name
out.mkdir(parents=True, exist_ok=False)
def run(*args):
    return subprocess.check_output(args, text=True, stderr=subprocess.STDOUT).strip()
sha = run('git', 'rev-parse', 'HEAD')
inputs = {}
for path in run('git', 'ls-files').splitlines():
    file = root / path
    if file.is_file():
        inputs[path] = hashlib.sha256(file.read_bytes()).hexdigest()
command = ['bash', './gradlew', *tasks, '--continue', '--no-daemon', '--stacktrace', '--console=plain',
           '--max-workers=1', '--no-configuration-cache', '-Pllvm.dir=/usr/lib/llvm-14',
           '-Dorg.gradle.jvmargs=-Xmx1536m -XX:MaxMetaspaceSize=768m -XX:ActiveProcessorCount=2 -Dfile.encoding=UTF-8',
           '-I', 'validation/pr17-resume/memory.init.gradle']
meta = {'sha': sha, 'command': command, 'start': datetime.datetime.now(datetime.timezone.utc).isoformat(),
        'jdk': run('java', '-version'), 'gradle': run('bash', './gradlew', '--version'),
        'sdk': run('cjc', '-v'), 'os': Path('/etc/os-release').read_text(),
        'llvm': run('/usr/lib/llvm-14/bin/llvm-config', '--version'),
        'sdkCoreSha256': hashlib.sha256((Path(os.environ['CANGJIE_STDLIB_MODULE']) / 'std/std.core.cjo').read_bytes()).hexdigest()}
(out / 'inputs-before.json').write_text(json.dumps(inputs, indent=2), encoding='utf-8')
(out / 'environment.json').write_text(json.dumps(meta, indent=2), encoding='utf-8')
start = time.time()
print(json.dumps({'sha': sha, 'start': meta['start'], 'command': command}), flush=True)
with (out / 'gradle.log').open('wb') as log:
    # 原始流同时落盘和透传；CI 必须能观察最后一个实际任务，而不是只看到运行状态。
    process = subprocess.Popen(command, stdout=subprocess.PIPE, stderr=subprocess.STDOUT)
    assert process.stdout is not None
    with process.stdout:
        while chunk := process.stdout.read1(65536):
            log.write(chunk)
            log.flush()
            sys.stdout.buffer.write(chunk)
            sys.stdout.buffer.flush()
    code = process.wait()
cases = []
for file in root.glob('**/build/test-results/**/*.xml'):
    if out in file.parents or file.stat().st_mtime < start:
        continue
    relative = file.relative_to(root)
    copy = out / 'xml' / relative
    copy.parent.mkdir(parents=True, exist_ok=True)
    shutil.copy2(file, copy)
    for case in ET.parse(file).getroot().iter('testcase'):
        failure = case.find('failure')
        error = case.find('error')
        bad = failure if failure is not None else error
        status = 'failed' if bad is not None else 'skipped' if case.find('skipped') is not None else 'passed'
        cases.append({'class': case.get('classname'), 'name': case.get('name'), 'status': status,
                      'report': str(relative), 'failure': None if bad is None else ''.join(bad.itertext())})
drift = [path for path, digest in inputs.items() if not (root / path).is_file() or
         hashlib.sha256((root / path).read_bytes()).hexdigest() != digest]
result = {'sha': sha, 'exitCode': code, 'end': datetime.datetime.now(datetime.timezone.utc).isoformat(),
          'counts': {key: sum(case['status'] == key for case in cases) for key in ['passed', 'failed', 'skipped']},
          'inputDrift': drift, 'cases': cases}
(out / 'results.json').write_text(json.dumps(result, indent=2), encoding='utf-8')
print(json.dumps({key: value for key, value in result.items() if key != 'cases'}, indent=2), flush=True)
sys.exit(code)
