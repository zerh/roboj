"""Prints the threads of the latest macOS crash report, for the automatic build."""
import glob, json, os

reports = sorted(glob.glob(os.path.expanduser('~/Library/Logs/DiagnosticReports/**/*.ips'), recursive=True), key=os.path.getmtime)
print('\n'.join(os.path.basename(r) for r in reports[-5:]))
for path in [r for r in reports if 'Shop' in r][-1:]:
    data = json.loads(open(path).read().split('\n', 1)[1])
    print(json.dumps(data.get('exception')), json.dumps(data.get('termination')), json.dumps(data.get('asi')))
    print('last exception:')
    images = data['usedImages']
    frames = data.get('lastExceptionBacktrace') or []
    for thread in [frames] + [t['frames'] for t in data['threads'] if t.get('triggered')]:
        for f in thread[:45]:
            print('  ', images[f['imageIndex']].get('name'), f.get('symbol', hex(f['imageOffset'])), f.get('symbolLocation', ''))
        print('crashed thread:')
