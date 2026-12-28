"""Keeps VERSION, CHANGELOG.md and the releases in agreement.

python3 tools/version.py check   fails if the version has no notes, or if the code changed after its release
python3 tools/version.py notes   prints the notes of the current version, for its release"""
import pathlib, re, subprocess, sys

ROOT = pathlib.Path(__file__).parent.parent
SHIPPED = ['core', 'desktop', 'lower', 'cli', 'phones', 'plugins', 'template', 'template-plugin']  # What ends up inside roboj.jar.

version = (ROOT / 'VERSION').read_text().strip()
sections = re.findall(r'^## \[(.+?)\][^\n]*\n(.*?)(?=^## \[|^\[.+?\]: |\Z)', (ROOT / 'CHANGELOG.md').read_text(), re.S | re.M)

if not re.fullmatch(r'\d+\.\d+\.\d+', version):
    sys.exit(f'VERSION must look like 1.2.3, not {version}')
if not sections or sections[0][0] != version:
    sys.exit(f'CHANGELOG.md must start with the notes of {version}')
if sys.argv[1] == 'notes':
    print(sections[0][1].strip() + '\n\nInstall or update: https://zerh.github.io/roboj/')
else:
    git = lambda *a: subprocess.run(['git', '-C', ROOT, *a], capture_output=True, text=True)
    tag = f'v{version}'
    if git('rev-parse', '-q', '--verify', f'refs/tags/{tag}').returncode == 0:
        changed = git('diff', '--name-only', tag, 'HEAD', '--', *SHIPPED).stdout.split()
        if changed:
            sys.exit(f'{tag} is already released and these files changed since. Raise VERSION and describe it in CHANGELOG.md:\n  ' + '\n  '.join(changed))
    print(f'{version} is consistent')
