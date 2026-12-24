"""Draws each sample in tools/site/samples with the simulator, in both languages, into docs/assets/shots.
Usage: java tools/Build.java && pip install pillow && python3 tools/site/shots.py"""
import os, pathlib, re, shutil, subprocess, sys
from PIL import Image

HERE = pathlib.Path(__file__).parent
ROOT = HERE.parent.parent
OUT = ROOT / 'docs/assets/shots'
WORK = ROOT / 'build/samples'
JAVA = pathlib.Path(os.environ['JAVA_HOME']) / 'bin'
IMPORTS = '''import static roboj.signal.Signal.listSignal;
import static roboj.signal.Signal.computed;
import static roboj.signal.Signal.signal;
import java.time.*;
import java.util.List;
import roboj.device.*;
import roboj.signal.*;
import roboj.ui.*;
'''
MAIN = {'hero': 'Home', 'layout': 'Shop', 'state': 'Cart', 'camera': 'NewProduct', 'dates': 'Delivery'}
EXTRA = 'class Orders extends Screen { Orders() { title("Orders"); } }\nclass Settings extends Screen { Settings() { title("Settings"); } }\n'
STEPS = {'layout': [], 'state': [], 'camera': ['tap:200,150', 'wait:600'], 'dates': ['tap:200,150', 'wait:500']}


def words(text, lang):
    return re.sub(r'\{([^{}|\n]*)\|([^{}|\n]*)\}', lambda m: m.group(1 if lang == 'en' else 2), text)


def run(name, java, css, lang, steps):
    d = WORK / name
    shutil.rmtree(d, ignore_errors=True)
    (d / 'src').mkdir(parents=True)
    (d / 'res').mkdir()
    (d / 'src' / f'{MAIN[name]}.java').write_text(IMPORTS + java + (EXTRA if name == 'layout' else ''))
    (d / 'src/Start.java').write_text(f'public class Start extends roboj.ui.App {{ public roboj.ui.Screen start() {{ return new {MAIN[name]}(); }} }}')
    (d / 'res/styles.css').write_text(css)
    for png in (HERE / 'samples' / name).glob('*.png'):
        shutil.copy(png, d / 'res')
    (d / 'roboj.properties').write_text(f'name=App\nid=app.sample\nmain=Start\nsimulator.photo={HERE.resolve()}/samples/camera/photo.png\n')
    region = 'US' if lang == 'en' else 'DO'
    subprocess.run([JAVA / 'java', '-Djava.awt.headless=true', f'-Duser.language={lang}', f'-Duser.country={region}',
                    '-cp', f'{ROOT}/roboj.jar:{WORK}/tool', 'roboj.desktop.Shots', d, *steps], check=True, stderr=subprocess.STDOUT)


def publish(png, name):
    Image.open(png).save(OUT / f'{name}.webp', quality=88, method=6)


ONLY = sys.argv[1:]
WORK.mkdir(parents=True, exist_ok=True)
OUT.mkdir(parents=True, exist_ok=True)
subprocess.run([JAVA / 'javac', '-cp', ROOT / 'roboj.jar', '-d', WORK / 'tool', HERE / 'roboj/desktop/Shots.java'], check=True, stderr=subprocess.STDOUT)
tmp = WORK / 'x.png'
for lang in ('en', 'es'):
    for name, steps in STEPS.items():
        if ONLY and name not in ONLY:
            continue
        java = words((HERE / f'samples/{name}/{MAIN[name]}.java').read_text(), lang)
        css = (HERE / f'samples/{name}/styles.css').read_text()
        dark = WORK / 'dark.png'
        run(name, java, css, lang, [*steps, f'save:{tmp}', 'dark', f'save:{dark}'])
        publish(tmp, f'{name}-{lang}')
        publish(dark, f'{name}-{lang}-dark')
    if ONLY and 'hero' not in ONLY:
        continue
    # The home page types these three lines one by one: one picture after each.
    lines = words((HERE / 'samples/hero/Home.java').read_text(), lang).split('\n')
    at = next(i for i, l in enumerate(lines) if l.strip() == 'add(') + 1
    for shown in range(4):
        body = lines[at:at + shown]
        if body:
            body[-1] = body[-1].rstrip(',')
        java = '\n'.join(lines[:at] + body + lines[at + 3:])
        saves = [f'save:{tmp}'] + ([f'tap:200,490', f'save:{WORK}/tap.png'] if shown == 3 else [])
        run('hero', java, (HERE / 'samples/hero/styles.css').read_text(), lang, saves)
        publish(tmp, f'hero-{lang}-{shown}')
    publish(WORK / 'tap.png', f'hero-{lang}-4')
