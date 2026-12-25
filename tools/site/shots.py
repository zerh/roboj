"""Draws each sample in tools/site/samples with the simulator, in both languages, into docs/assets/shots.
Usage: java tools/Build.java && pip install pillow cairocffi && python3 tools/site/shots.py"""
import os, pathlib, re, shutil, subprocess, sys
from PIL import Image, ImageChops
import pieces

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
import roboj.data.*;
import roboj.device.*;
import roboj.map.*;
import roboj.signal.*;
import roboj.ui.*;
import roboj.ui.Stack;
'''
MAIN = {'hero': 'Home', 'layout': 'Shop', 'state': 'Cart', 'camera': 'NewProduct', 'dates': 'Delivery', 'map': 'Delivery'}
EXAMPLES = ['cards', 'labels', 'inbox', 'signin', 'profile', 'prices', 'summary', 'chat', 'floating', 'motion', 'explore', 'booking', 'player']
EXTRA = 'class Orders extends Screen { Orders() { title("Orders"); } }\nclass Settings extends Screen { Settings() { title("Settings"); } }\n'
STEPS = {'first1': [], 'first2': ['tap:140,140', 'type:{Milk|Leche}', 'tap:345,140'],
         'first3': ['tap:140,140', 'type:{Milk|Leche}', 'tap:345,140', 'wait:300', 'type:{Coffee|Café}', 'tap:345,140', 'wait:300', 'type:{Bread|Pan}', 'tap:345,140', 'wait:300', 'tap:120,215', 'wait:500'],
         'boxes': [], 'signup': ['tap:120,140', 'type:ana@mail.com', 'tap:30,393', 'wait:300'], 'skeleton': [], 'gallery': [], 'drawing': [],
         'expenses': ['tap:100,140', 'type:{Food|Comida}', 'tap:290,140', 'type:40', 'tap:355,140', 'wait:300', 'tap:100,140', 'type:{Transport|Transporte}', 'tap:290,140', 'type:25', 'tap:355,140', 'wait:300', 'tap:100,140', 'type:{Food|Comida}', 'tap:290,140', 'type:18', 'tap:355,140', 'wait:300', 'tap:100,140', 'type:{Books|Libros}', 'tap:290,140', 'type:30', 'tap:355,140', 'wait:300'],
         'layout': [], 'state': [], 'camera': ['tap:200,150', 'wait:600'], 'dates': ['tap:200,150', 'wait:500'], 'map': ['wait:900'],
         **{e: [] for e in EXAMPLES}}
STEPS['inbox'] = ['hold:300,225,190,225']
STEPS['player'] = ['tap:196,666', 'wait:300', 'tap:150,578', 'wait:500']
STEPS['signin'] = ['tap:195,447', 'type:ana@mail.com', 'tap:195,513', 'type:secret', 'wait:300']


def words(text, lang):
    return re.sub(r'\{([^{}|\n]*)\|([^{}|\n]*)\}', lambda m: m.group(1 if lang == 'en' else 2), text)


def main(name):
    return MAIN.get(name) or next((HERE / 'samples' / name).glob('*.java')).stem


def run(name, java, css, lang, steps):
    d = WORK / name
    shutil.rmtree(d, ignore_errors=True)
    (d / 'src').mkdir(parents=True)
    (d / 'res').mkdir()
    (d / 'src' / f'{main(name)}.java').write_text(IMPORTS + java + (EXTRA if name == 'layout' else ''))
    (d / 'src/Start.java').write_text(f'public class Start extends roboj.ui.App {{ public roboj.ui.Page start() {{ return new {main(name)}(); }} }}')
    (d / 'res/styles.css').write_text(css)
    for png in (HERE / 'samples' / name).glob('*.png'):
        shutil.copy(png, d / 'res')
    if name == 'map':
        subprocess.run([sys.executable, HERE / 'town.py', d / 'res/map'], check=True)
    (d / 'roboj.properties').write_text(f'name=App\nid=app.sample\nmain=Start\nsimulator.photo={HERE.resolve()}/samples/camera/photo.png\n')
    draw(d, lang, steps)


def draw(d, lang, steps):
    region = 'US' if lang == 'en' else 'DO'
    subprocess.run([JAVA / 'java', '-Djava.awt.headless=true', f'-Duser.language={lang}', f'-Duser.country={region}',
                    '-cp', f'{ROOT}/roboj.jar:{WORK}/tool', 'roboj.desktop.Shots', d, *steps], check=True, stderr=subprocess.STDOUT)


def film(folder, name, length, every=50):
    """An animated picture of something that repeats. It is drawn during many turns, because this computer does
    not draw as fast as a phone, and one frame is taken for each moment of a turn."""
    moments = {}
    for f in folder.glob('*.png'):
        at = int(f.stem) % length
        slot = at // every * every
        if slot not in moments or abs(at - slot) < moments[slot][0]:
            moments[slot] = (at - slot, f)
    assert len(moments) > length // every * 0.9, f'only {len(moments)} moments'
    slots = sorted(moments)
    pictures = [Image.open(moments[s][1]).convert('RGBA') for s in slots]
    times = [b - a for a, b in zip(slots, slots[1:] + [length])]
    pictures[0].save(OUT / f'{name}.webp', save_all=True, append_images=pictures[1:], duration=times, loop=0, quality=80, method=4)


def publish(png, name):
    Image.open(png).save(OUT / f'{name}.webp', quality=88, method=6)


ONLY = sys.argv[1:]
# The shop in examples/, in Spanish.
SHOP = {'My shop': 'Mi tienda', 'Products': 'Productos', 'Orders': 'Pedidos', 'Settings': 'Ajustes', 'Search': 'Buscar', 'Out of stock': 'Agotado',
        ' left': ' disponibles', ' in stock': ' disponibles', 'Delivery': 'Entrega', ' products to restock': ' productos por reponer',
        'Remind me in 5 seconds': 'Recordarme en 5 segundos', 'Share list': 'Compartir lista', 'Ground coffee': 'Café molido',
        'Passion fruit juice': 'Jugo de chinola', 'Soap': 'Jabón'}


# What is touched before taking the picture, and what part of the screen it is. Without a part, all that is not empty.
TOUCH = {'list_swipe': ['hold:330,100,215,100'], 'select_open': ['tap:196,97', 'wait:500'], 'field_password': [], 'image': ['wait:500'], 'image_shapes': ['wait:500']}
PART = {'select_open': (510, 806)}


def draw_piece(name, java, css, lang):
    """The piece without the phone around it."""
    d = WORK / f'piece_{name}'
    shutil.rmtree(d, ignore_errors=True)
    (d / 'src').mkdir(parents=True)
    (d / 'res').mkdir()
    (d / 'src/Piece.java').write_text(IMPORTS + 'import java.util.*;\n' + words(pieces.screen(java), lang))
    (d / 'src/Start.java').write_text('public class Start extends roboj.ui.App { public roboj.ui.Page start() { return new Piece(); } }')
    (d / 'res/styles.css').write_text('Screen { padding: 16; gap: 12; }\n' + words(css, lang))
    shutil.copy(HERE / 'samples/camera/photo.png', d / 'res')
    (d / 'roboj.properties').write_text('name=App\nid=app.sample\nmain=Start\n')
    light, dark = WORK / 'light.png', WORK / 'dark.png'
    draw(d, lang, [*TOUCH.get(name, []), f'save:{light}', 'dark', f'save:{dark}'])
    part = PART.get(name)
    for png, end in ((light, ''), (dark, '-dark')):
        # Twice the size, with 20 points around the phone and the clock above.
        screen = Image.open(png).convert('RGB').crop((40, 40 + 59 * 2, 40 + 393 * 2, 40 + 760 * 2))
        if part:
            screen = Image.open(png).convert('RGB').crop((40, 40 + part[0] * 2, 40 + 393 * 2, 40 + part[1] * 2))
        else:
            empty = Image.new('RGB', screen.size, screen.getpixel((4, 4)))
            seen = ImageChops.difference(screen, empty).convert('L').point(lambda v: 255 if v > 3 else 0)
            screen = screen.crop((0, 0, screen.width, seen.getbbox()[3] + 32))
        screen.save(OUT / f'piece-{name}-{lang}{end}.webp', quality=88, method=6)


def shop(lang, steps):
    d = WORK / f'shop-{lang}'
    if not d.exists():
        shutil.copytree(ROOT / 'examples/shop', d, ignore=shutil.ignore_patterns('build', 'android', 'ios'))
        if lang == 'es':
            for f in (d / 'src').rglob('*.java'):
                text = f.read_text()
                for a, b in SHOP.items():
                    text = text.replace(f'"{a}"', f'"{b}"')
                    text = text.replace(f"'{a}'", f"'{b}'")  # In the SQL.
                f.write_text(text)
    shutil.rmtree(d / 'build', ignore_errors=True)
    draw(d, lang, steps)


WORK.mkdir(parents=True, exist_ok=True)
OUT.mkdir(parents=True, exist_ok=True)
subprocess.run([JAVA / 'javac', '-cp', ROOT / 'roboj.jar', '-d', WORK / 'tool', HERE / 'roboj/desktop/Shots.java'], check=True, stderr=subprocess.STDOUT)
tmp = WORK / 'x.png'
for lang in ('en', 'es'):
    for name, java, css in pieces.pieces():
        if not ONLY or 'pieces' in ONLY or f'piece-{name}' in ONLY:
            draw_piece(name, java, css, lang)
    for name, steps in STEPS.items():
        if ONLY and name not in ONLY:
            continue
        java = words((HERE / f'samples/{name}/{main(name)}.java').read_text(), lang)
        css = (HERE / f'samples/{name}/styles.css').read_text()
        dark = WORK / 'dark.png'
        steps = [words(s, lang) for s in steps]
        run(name, java, css, lang, [*steps, f'save:{tmp}', 'dark', f'save:{dark}'])
        publish(tmp, f'{name}-{lang}')
        publish(dark, f'{name}-{lang}-dark')
        if name == 'motion':
            for mode in ('light', 'dark'):
                folder = WORK / f'film-{mode}'
                shutil.rmtree(folder, ignore_errors=True)
                folder.mkdir()
                run(name, java, css, lang, [mode, 'wait:600', f'film:{folder},24000'])
                film(folder, f'{name}-{lang}{"-dark" if mode == "dark" else ""}-moving', 1200)
        if name == 'labels':
            # The same screen without its styles, for the guide.
            run(name, java, '', lang, [f'save:{tmp}', 'dark', f'save:{dark}'])
            publish(tmp, f'{name}-plain-{lang}')
            publish(dark, f'{name}-plain-{lang}-dark')
    if not ONLY or 'shop' in ONLY:
        shutil.rmtree(WORK / f'shop-{lang}', ignore_errors=True)
        a, b, c = WORK / 'a.png', WORK / 'b.png', WORK / 'c.png'
        shop(lang, [f'save:{a}', 'device:ANDROID', 'dark', 'tap:206,860', f'save:{b}', 'light', 'device:TABLET', 'tap:100,110', f'save:{c}'])
        publish(a, f'iphone-{lang}')
        publish(b, f'android-{lang}')
        publish(c, f'tablet-{lang}')
    if not ONLY or 'error' in ONLY:
        java = words((HERE / 'samples/hero/Home.java').read_text(), lang)
        css = (HERE / 'samples/hero/styles.css').read_text().replace('border-radius: 20', 'border-raduis: 20')
        run('hero', java, css, lang, [f'save:{tmp}'])
        publish(tmp, f'error-{lang}')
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
