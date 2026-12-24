"""Generates docs/ (English) and docs/es/ (Spanish). Usage: pip install markdown && python3 tools/site/build.py"""
import html, pathlib, re, unicodedata
import markdown

HERE = pathlib.Path(__file__).parent
DOCS = HERE.parent.parent / 'docs'
REPO = 'https://github.com/zerh/roboj'
MARK = '<svg viewBox="0 0 24 24" aria-hidden="true"><rect width="24" height="24" rx="6" fill="#006af5"/><path d="M14 7v7a3.5 3.5 0 0 1-7 0" fill="none" stroke="#fff" stroke-width="2.2" stroke-linecap="round"/><circle cx="17.4" cy="7" r="1.4" fill="#fff"/></svg>'

MAIN = {'layout': 'Shop', 'state': 'Cart', 'camera': 'NewProduct', 'dates': 'Delivery'}

T = {
    'en': dict(
        title='RoboJ: iOS and Android apps in Java 25',
        description='Write one app in Java 25 and see it on your desktop as you type. Runs on iOS and Android.',
        guide='Guide', copy='Copy', start='Get started', github='View on GitHub',
        h1='iOS and Android apps, in Java',
        lead='Write one codebase in Java 25. Every time you save, the phone on your desktop shows it.',
        hero='A phone showing the app that the code describes', replay='Replay', saved='Saved, phone updated', typing='Typing',
        tour='The code, and its screen', tourp='Each phone is drawn by the exact files next to it. Only the imports are left out.',
        tabs=dict(layout='Structure', state='State', camera='Camera', dates='Dates and reminders'),
        about=dict(layout='An AppLayout and a list. Orders and Settings are two more screens like Products.',
                   state='The total and the buttons follow the signals. Nothing to refresh by hand.',
                   camera='This is after tapping Take photo. RoboJ declares the permission and asks for it.',
                   dates='This is after tapping the date field. The calendar speaks the language of the phone.'),
        light='Light', dark='Dark',
        real='Same app, real systems', realp='The example shop, captured by the automatic build on each platform.',
        android='Android emulator', ios='iPhone simulator', desk='RoboJ simulator',
        nots='What you skip',
        list=[('Android Studio to see your app', 'The simulator reloads in under a second and keeps your place.'),
              ('Permission files', 'Use the camera and RoboJ declares the permission and asks for it.'),
              ('A second language', 'Records, sealed types and pattern matching from Java 25, on both phones.'),
              ('Guessing at style errors', 'Unsupported CSS tells you the line and suggests a fix.'),
              ('Two versions of each screen', 'The same components draw on iOS, Android and your desktop.')],
        try_='Try it now', tryp='All you need is JDK 25.',
        status='RoboJ is experimental. Every change is built for both platforms and opened in their simulators.',
        foot='MIT license. Not affiliated with RoboVM, MobiVM, Vaadin, Google or Apple.',
        guideh='Guide', search='Search'),
    'es': dict(
        title='RoboJ: apps para iOS y Android en Java 25',
        description='Escribe una sola app en Java 25 y mírala en tu escritorio mientras la haces. Funciona en iOS y Android.',
        guide='Guía', copy='Copiar', start='Empezar', github='Ver en GitHub',
        h1='Apps para iOS y Android, en Java',
        lead='Escribe un solo código en Java 25. Cada vez que guardas, el teléfono de tu escritorio lo muestra.',
        hero='Un teléfono con la app que describe el código', replay='Repetir', saved='Guardado, teléfono actualizado', typing='Escribiendo',
        tour='El código y su pantalla', tourp='Cada teléfono sale exactamente de los archivos que tiene al lado. Solo faltan los imports.',
        tabs=dict(layout='Estructura', state='Estado', camera='Cámara', dates='Fechas y avisos'),
        about=dict(layout='Un AppLayout y una lista. Pedidos y Ajustes son dos pantallas más, como Productos.',
                   state='El total y los botones siguen a los signals. No hay que refrescar nada a mano.',
                   camera='Así queda después de tocar Tomar foto. RoboJ declara el permiso y lo pide.',
                   dates='Así queda después de tocar la fecha. El calendario habla el idioma del teléfono.'),
        light='Claro', dark='Oscuro',
        real='La misma app, en sistemas reales', realp='La tienda de ejemplo, capturada por la compilación automática en cada plataforma.',
        android='Emulador de Android', ios='Simulador de iPhone', desk='Simulador de RoboJ',
        nots='Lo que te ahorras',
        list=[('Android Studio para ver tu app', 'El simulador se recarga en menos de un segundo y conserva dónde estabas.'),
              ('Archivos de permisos', 'Usas la cámara, y RoboJ declara el permiso y lo pide.'),
              ('Un segundo lenguaje', 'Records, tipos sellados y patrones de Java 25, en ambos teléfonos.'),
              ('Adivinar errores de estilo', 'El CSS que no se soporta dice en qué línea está y sugiere cómo corregirlo.'),
              ('Dos versiones de cada pantalla', 'Los mismos componentes se dibujan en iOS, en Android y en tu escritorio.')],
        try_='Pruébalo ahora', tryp='Solo necesitas el JDK 25.',
        status='RoboJ es experimental. Cada cambio se compila para ambas plataformas y se abre en sus simuladores.',
        foot='Licencia MIT. Sin relación con RoboVM, MobiVM, Vaadin, Google ni Apple.',
        guideh='Guía', search='Buscar'),
}

JAVA = 'public|private|protected|static|final|class|record|sealed|interface|implements|extends|new|return|switch|case|default|void|int|var|boolean|byte|assert|null|true|false|when'


def paint(code, language):
    """Minimal colors, without JavaScript."""
    if language not in ('java', 'css', 'bash', 'properties'):
        return html.escape(code, quote=False)
    if language == 'java':
        rule = r'(?P<note>//[^\n]*)|(?P<str>"(?:\\.|[^"\\\n])*")|(?P<kw>\b(?:%s)\b)|(?P<type>\b[A-Z][A-Za-z]+\b)' % JAVA
    elif language == 'css':
        rule = r'(?P<note>/\*.*?\*/)|(?P<kw>--[\w-]+|@media)|(?P<type>[.:]?[A-Za-z][\w-]*(?=[^;{}]*\{))|(?P<str>#[0-9a-fA-F]{3,8}\b)'
    else:
        rule = r'(?P<note>(?<=\s)#[^\n]*|^#[^\n]*)'
    out, at = [], 0
    for m in re.finditer(rule, code, re.S | re.M):
        out += [html.escape(code[at:m.start()], quote=False), f'<span class="{m.lastgroup}">{html.escape(m.group(), quote=False)}</span>']
        at = m.end()
    return ''.join(out) + html.escape(code[at:], quote=False)


def block(code, language):
    return f'<div class="block"><pre tabindex="0"><code>{paint(code, language)}</code></pre></div>'


def page(lang, name, body, depth):
    t, up = T[lang], '../' * depth
    en, es = (up + p for p in (('guide/', 'es/guide/') if name == 'guide' else ('', 'es/')))
    home = up + ('es/' if lang == 'es' else '')
    title = t['title'] if name == 'home' else f"{t['guideh']} · RoboJ"
    current = lambda on: ' aria-current="page"' if on else ''
    return f'''<!DOCTYPE html>
<html lang="{lang}">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>{title}</title>
<meta name="description" content="{t['description']}">
<meta property="og:title" content="{title}">
<meta property="og:description" content="{t['description']}">
<meta property="og:image" content="https://zerh.github.io/roboj/assets/social-{lang}.png">
<meta name="twitter:card" content="summary_large_image">
<link rel="alternate" hreflang="en" href="{en or './'}">
<link rel="alternate" hreflang="es" href="{es}">
<link rel="icon" href="{up}assets/icon.svg">
<link rel="stylesheet" href="{up}assets/style.css">
</head>
<body data-copy="{t['copy']}">
<header class="bar"><nav>
  <a class="brand" href="{home or './'}">{MARK}RoboJ</a>
  <a href="{home}guide/"{current(name == 'guide')}>{t['guide']}</a>
  <a href="{REPO}">GitHub</a>
  <span class="lang"><a href="{en or './'}" lang="en" hreflang="en"{current(lang == 'en')}>EN</a><a href="{es}" lang="es" hreflang="es"{current(lang == 'es')}>ES</a></span>
</nav></header>
{body}
<footer><div class="wrap">{t['foot']}</div></footer>
<script src="{up}assets/site.js" defer></script>
</body>
</html>
'''


def words(text, lang):
    return re.sub(r'\{([^{}|\n]*)\|([^{}|\n]*)\}', lambda m: m.group(1 if lang == 'en' else 2), text)


def files(key, main, lang, java=None):
    """A code panel with two files: the screen and its styles."""
    source = lambda f: words((HERE / 'samples' / key / f).read_text(), lang).rstrip('\n')
    java = java or paint(source(main + '.java'), 'java')
    tab = lambda i, name: f'<button role="tab" id="{key}-t{i}" aria-controls="{key}-f{i}" aria-selected="{str(i == 0).lower()}" tabindex="{-i}">{name}</button>'
    pane = lambda i, code: f'<div class="block" role="tabpanel" id="{key}-f{i}" aria-labelledby="{key}-t{i}"{" hidden" if i else ""}><pre tabindex="0"><code>{code}</code></pre></div>'
    return (f'<div class="files"><div class="names" role="tablist">{tab(0, main + ".java")}{tab(1, "styles.css")}</div>'
            f'{pane(0, java)}{pane(1, paint(source("styles.css"), "css"))}</div>')


def typed(lang):
    """The hero code: the lines inside add(...) are typed one by one."""
    lines = words((HERE / 'samples/hero/Home.java').read_text(), lang).rstrip('\n').split('\n')
    at = next(i for i, l in enumerate(lines) if l.strip() == 'add(') + 1
    out = []
    for i, line in enumerate(lines):
        code = paint(line, 'java')
        if at <= i < at + 3:
            comma = line.endswith(',')
            code = f'<span class="typed" style="--n:{len(line)}">{code[:-1] if comma else code}{"<i>,</i>" if comma else ""}</span>'
        out.append(code)
    return '\n'.join(out)


def home(lang):
    t, up = T[lang], '../' if lang == 'es' else ''
    shot = lambda name, alt='', cls='', lazy=True: f'<img src="{up}assets/shots/{name}.webp" width="866" height="1784" alt="{alt}"{f" class={cls}" if cls else ""}{" loading=lazy" if lazy else ""}>'
    frames = ''.join(shot(f'hero-{lang}-{i}', t['hero'] if i == 4 else '', 'on' if i == 4 else '', False) for i in range(5))
    tabs = ''.join(f'<button role="tab" id="t-{k}" aria-controls="p-{k}" aria-selected="{str(i == 0).lower()}" tabindex="{0 if i == 0 else -1}">{v}</button>' for i, (k, v) in enumerate(t['tabs'].items()))
    panes = ''.join(
        f'<div class="pane" role="tabpanel" id="p-{k}" aria-labelledby="t-{k}"{"" if i == 0 else " hidden"}>'
        f'<div>{files(k, MAIN[k], lang)}<p class="about">{t["about"][k]}</p></div>'
        f'<div class="screen">{shot(f"{k}-{lang}", v, "light")}{shot(f"{k}-{lang}-dark", v, "dark")}</div></div>'
        for i, (k, v) in enumerate(t['tabs'].items()))
    real = ''.join(f'<figure><div class="device {k}"><img src="{up}assets/shots/real-{k}.webp" alt="{t[k]}" loading="lazy"></div><figcaption>{t[k]}</figcaption></figure>'
                   for k in ('ios', 'android', 'desk') if (DOCS / f'assets/shots/real-{k}.webp').exists())
    nots = ''.join(f'<div><dt>{a}</dt><dd>{b}</dd></div>' for a, b in t['list'])
    app = 'mi-app' if lang == 'es' else 'my-app'
    example = f'git clone https://github.com/zerh/roboj\ncd roboj\n./roboj create {app}\ncd {app}\n./roboj dev'
    return f'''<main>
<section class="wrap hero">
  <h1>{t['h1']}</h1>
  <div class="intro">
    <p>{t['lead']}</p>
    <div class="actions"><a class="button" href="guide/">{t['start']}</a><a class="quiet" href="{REPO}">{t['github']}</a></div>
  </div>
</section>
<section class="wrap"><div class="stage" data-saved="{t['saved']}" data-typing="{t['typing']}">
  <div class="editor">{files('hero', 'Home', lang, typed(lang))}<div class="status"><span></span><button type="button" hidden>{t['replay']}</button></div></div>
  <div class="live">{frames}<b class="touch"></b></div>
</div></section>
<section class="wrap section tour">
  <h2>{t['tour']}</h2>
  <p class="sub">{t['tourp']}</p>
  <div class="controls"><div role="tablist" class="tabs">{tabs}</div>
  <div class="mode" role="group"><button type="button" aria-pressed="false">{t['light']}</button><button type="button" aria-pressed="false">{t['dark']}</button></div></div>
  {panes}
</section>
{f'''<section class="wrap section">
  <h2>{t["real"]}</h2>
  <p class="sub">{t["realp"]}</p>
  <div class="real">{real}</div>
</section>''' if real else ''}
<section class="wrap section skip">
  <h2>{t['nots']}</h2>
  <dl>{nots}</dl>
</section>
<section class="wrap"><div class="try">
  <div><h2>{t['try_']}</h2><p>{t['tryp']}</p><a class="button" href="guide/">{t['guide']}</a></div>
  {block(example, 'bash')}
</div><p class="fine">{t['status']}</p></section>
</main>'''


def slug(s):
    s = unicodedata.normalize('NFD', s.lower())
    return re.sub(r'[^a-z0-9]+', '-', ''.join(c for c in s if not unicodedata.combining(c))).strip('-')


def guide(lang):
    t = T[lang]
    source = (HERE / f'guide.{lang}.md').read_text()
    links, sections = [], []
    for part in re.split(r'^## ', source, flags=re.M)[1:]:
        title, text = part.split('\n', 1)
        blocks = []

        def keep(m):
            blocks.append(block(m.group(2).rstrip('\n'), m.group(1)))
            return f'\n\nBLOCK{len(blocks) - 1}END\n\n'
        text = re.sub(r'^```(\w*)\n(.*?)^```$', keep, text, flags=re.S | re.M)
        body = markdown.markdown(text, extensions=['tables'])
        body = re.sub(r'<p>BLOCK(\d+)END</p>', lambda m: blocks[int(m.group(1))], body)
        links.append(f'<a href="#{slug(title)}">{title}</a>')
        sections.append(f'<section id="{slug(title)}"><h2>{title}</h2>{body}</section>')
    return f'''<main class="wrap docs">
<aside class="toc"><input type="search" placeholder="{t['search']}" aria-label="{t['search']}"><nav aria-label="{t['guideh']}">{''.join(links)}</nav></aside>
<article><h1>{t['guideh']}</h1>{''.join(sections)}</article>
</main>'''


for lang in T:
    root = DOCS if lang == 'en' else DOCS / 'es'
    base = 0 if lang == 'en' else 1
    (root / 'guide').mkdir(parents=True, exist_ok=True)
    (root / 'index.html').write_text(page(lang, 'home', home(lang), base))
    (root / 'guide/index.html').write_text(page(lang, 'guide', guide(lang), base + 1))
(DOCS / 'assets/icon.svg').write_text(MARK.replace('<svg ', '<svg xmlns="http://www.w3.org/2000/svg" '))
