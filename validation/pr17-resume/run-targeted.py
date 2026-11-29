"""读取受测提交中的同一 CI 定向列表，交给原 Linux 环境与归档 runner。"""
from pathlib import Path
import shlex
import subprocess
import sys

root = Path(__file__).resolve().parents[2]
workflow = (root / '.github/workflows/main-tests.yml').read_text(encoding='utf-8')
prefix = 'python3 validation/pr17-resume/run-linux.py ci-targeted'
block = workflow[workflow.index(prefix):].split('\n\n', 1)[0]
command = shlex.split(block.replace('\\\n', ' '))
assert command[:3] == ['python3', 'validation/pr17-resume/run-linux.py', 'ci-targeted']
sys.exit(subprocess.call(['bash', 'validation/pr17-resume/env-linux.sh', sys.argv[1], *command[3:]], cwd=root))
