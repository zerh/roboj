"""Makes phones/languages/icudt68l.dat, the dates, numbers and currencies of every language for iPhone.

The Java of MobiVM only has those of English. It takes others from this file if it is next to the app
(android_icu_impl_ICUBinary.cpp). The base is the data that it already has, and the languages are those
of ICU 67, which its maintainers publish in npm and have the same format. What Java has no way to ask for
is left out: other calendars, "two days ago", ranges of dates, plurals of currencies...

    apt install icu-devtools
    python3 tools/languages.py <folder with the sources of MobiVM 3.0.2>
"""
import gzip, re, shutil, subprocess, sys, tempfile
from pathlib import Path
from icu_res import Res, txt

HEADER = Path(sys.argv[1]) / 'compiler/rt/android/libcore.luni4/src/main/native/icudt68l.dat.gz.h'
OUT = Path(__file__).resolve().parent.parent / 'phones/languages/icudt68l.dat'
# These are not languages, and MobiVM has its own.
NOT_LANGUAGES = {'supplementalData', 'metadata', 'icuver', 'icustd', 'likelySubtags', 'numberingSystems', 'langInfo', 'keyTypeData',
                 'zoneinfo64', 'metaZones', 'windowsZones', 'timezoneTypes', 'genderList', 'currencyNumericCodes'}
# They do not use the texts of the others.
SMALL = {'res_index', 'plurals', 'pluralRanges', 'dayPeriods'}
# Of dates and numbers. The rest of each language is never read by Java.
USED = {'calendar', 'NumberElements', 'Version', '%%Parent', '%%ALIAS', 'contextTransforms', 'layout'}
# Those of java.time. "generic" is what they have in common.
CALENDARS = {'gregorian', 'buddhist', 'japanese', 'roc', 'islamic', 'generic'}
OTHER_DATES = {'intervalFormats', 'availableFormats', 'appendItems'}


def plain(v):
    return isinstance(v, dict)


def calendars(all):
    out = {}
    for name, c in all.items():
        if name == 'default':
            out[name] = c
        elif name in CALENDARS:
            # DateTimePatternGenerator, which java.time uses, asks for these of the usual calendar.
            unused = {'intervalFormats'} if name == 'gregorian' else OTHER_DATES
            out[name] = {k: v for k, v in c.items() if k not in unused} if plain(c) else c
    return out


def numbers(all):
    return {k: {a: b for a, b in v.items() if a not in ('patternsLong', 'patternsShort')} if plain(v) else v for k, v in all.items()}


def prune(folder, bundle):
    if folder == 'curr':
        return {k: v for k, v in bundle.items() if k != 'CurrencyPlurals'}
    out = {k: v for k, v in bundle.items() if k in USED}
    if plain(out.get('calendar')):
        out['calendar'] = calendars(out['calendar'])
    if plain(out.get('NumberElements')):
        out['NumberElements'] = numbers(out['NumberElements'])
    return {k: v for k, v in out.items() if v != {}}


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
        pool = Res((full / folder / 'pool.res').read_bytes())
        text, names = t / 'text' / folder, []
        text.mkdir(parents=True, exist_ok=True)
        for f in sorted((full / folder).glob('*.res')):
            if f.stem in NOT_LANGUAGES or f.stem == 'pool':
                continue
            if f.stem in SMALL:
                shutil.copy(f, base / folder / f.name)
                continue
            res = Res(f.read_bytes(), pool)
            bundle = res.get()
            if f.stem != 'root':
                bundle = prune(folder, bundle)
            head = f.stem + (':table(nofallback)' if res.noFall else '')
            (text / f'{f.stem}.txt').write_text(head + '{\n' + ''.join(txt(k, v) for k, v in bundle.items()) + '}\n')
            names.append(f'{f.stem}.txt')
        out = base / folder
        run('genrb', '-q', '--writePoolBundle', '-s', text, '-d', out, *names, stdout=subprocess.DEVNULL)
        run('genrb', '-q', '--usePoolBundle', out, '-s', text, '-d', out, *names, stdout=subprocess.DEVNULL)
    (t / 'list.txt').write_text('\n'.join(sorted(str(f.relative_to(base)) for f in base.rglob('*') if f.is_file())) + '\n')
    OUT.parent.mkdir(parents=True, exist_ok=True)
    run('icupkg', '-tl', '-s', base, '-a', t / 'list.txt', 'new', OUT)
print(OUT, OUT.stat().st_size)
