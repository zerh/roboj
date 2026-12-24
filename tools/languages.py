"""Makes phones/languages/icudt68l.dat, the dates, numbers and currencies of every language for iPhone.

The Java of MobiVM only has those of English. It takes others from this file if it is next to the app
(android_icu_impl_ICUBinary.cpp). The base is the data that it already has, and the languages are those
of ICU 67, which its maintainers publish in npm and have the same format.

    apt install icu-devtools
    python3 tools/languages.py <folder with the sources of MobiVM 3.0.2>
"""
import gzip, re, shutil, subprocess, sys, tempfile
from pathlib import Path

HEADER = Path(sys.argv[1]) / 'compiler/rt/android/libcore.luni4/src/main/native/icudt68l.dat.gz.h'
OUT = Path(__file__).resolve().parent.parent / 'phones/languages/icudt68l.dat'
# These are not languages, and MobiVM has its own.
NOT_LANGUAGES = {'supplementalData', 'metadata', 'icuver', 'icustd', 'likelySubtags', 'numberingSystems', 'langInfo', 'keyTypeData',
                 'zoneinfo64', 'metaZones', 'windowsZones', 'timezoneTypes', 'genderList', 'currencyNumericCodes'}


def run(*command, **more):
    subprocess.run([str(c) for c in command], check=True, **more)


with tempfile.TemporaryDirectory() as t:
    t = Path(t)
    base, full = t / 'base', t / 'full'
    base.mkdir(), full.mkdir()
    data = bytes(int(x, 16) for x in re.findall(r'0x([0-9a-fA-F]{2})', HEADER.read_text()))
    (t / 'icudt68l.dat').write_bytes(gzip.decompress(data))
    run('icupkg', '-d', base, '-x', '*', t / 'icudt68l.dat')
    run('npm', 'pack', 'icu4c-data@0.67.2', cwd=t, stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
    run('tar', 'xzf', 'icu4c-data-0.67.2.tgz', cwd=t)
    run('icupkg', '-d', full, '-x', '*', t / 'package/icudt67l.dat')
    # A folder goes whole, because its files share texts: the dates and numbers, and the currencies.
    for folder in ('.', 'curr'):
        for f in (full / folder).glob('*.res'):
            if f.stem not in NOT_LANGUAGES:
                shutil.copy(f, base / folder / f.name)
    (t / 'list.txt').write_text('\n'.join(sorted(str(f.relative_to(base)) for f in base.rglob('*') if f.is_file())) + '\n')
    OUT.parent.mkdir(parents=True, exist_ok=True)
    run('icupkg', '-tl', '-s', base, '-a', t / 'list.txt', 'new', OUT)
print(OUT, OUT.stat().st_size)
