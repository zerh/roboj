"""Generates docs/ (English) and docs/es/ (Spanish). Usage: pip install markdown && python3 tools/site/build.py"""
import html, pathlib, re, unicodedata
import markdown

HERE = pathlib.Path(__file__).parent
DOCS = HERE.parent.parent / 'docs'
REPO = 'https://github.com/zerh/roboj'
MARK = '<svg viewBox="0 0 24 24" aria-hidden="true"><rect width="24" height="24" rx="6" fill="#006af5"/><path d="M14 7v7a3.5 3.5 0 0 1-7 0" fill="none" stroke="#fff" stroke-width="2.2" stroke-linecap="round"/><circle cx="17.4" cy="7" r="1.4" fill="#fff"/></svg>'

MAIN = {'layout': 'Shop', 'state': 'Cart', 'camera': 'NewProduct', 'dates': 'Delivery', 'map': 'Delivery'}

INSTALL = {
    'macOS': 'curl -fsSL https://zerh.github.io/roboj/install.sh | sh',
    'Linux': 'curl -fsSL https://zerh.github.io/roboj/install.sh | sh',
    'Windows': 'irm https://zerh.github.io/roboj/install.ps1 | iex',
}

T = {
    'en': dict(
        title='RoboJ: iOS and Android apps in Java',
        description='Write one app in Java and see it on your desktop as you type. Runs on iOS and Android. Supports up to Java 25.',
        guide='Guide', copy='Copy', copied='Copied', github='GitHub',
        h1='One Java app for iPhone and Android',
        lead='Write it once. See it on your desktop every time you save. Run it on both phones.',
        paste=dict(macOS='Paste it in Terminal', Linux='Paste it in your terminal', Windows='Paste it in PowerShell'),
        needs='Supports up to Java 25. Uses the JDK you already have, from version 21.', script='Read the script',
        phones='The same shop app on an iPhone in light mode and on an Android phone in dark mode',
        live='Save, and the phone is already there', livep='This is a real screen, drawn by the simulator after each line. There is no emulator to wait for.',
        hero='A phone showing the app that the code describes', replay='Replay', saved='Saved, phone updated', typing='Typing',
        tour='See what your code becomes', tourp='Each phone is drawn by the exact files next to it. Only the imports are left out.',
        tabs=dict(layout='Structure', state='State', camera='Camera', dates='Dates and reminders'),
        about=dict(layout='An AppLayout and a list. Orders and Settings are two more screens like Products.',
                   state='The total and the buttons follow the signals. Nothing to refresh by hand.',
                   camera='This is after tapping Take photo.',
                   dates='This is after tapping the date field. The calendar speaks the language of the phone.'),
        wide='Tablets come included', widep='AppLayout turns its tabs into a side menu when there is room. The code does not change.', widealt='The shop app on a tablet, with a side menu',
        perm='You use the camera. RoboJ does the paperwork.', permp='It reads your code, declares each permission on both systems and asks for it the first time.', write='You write', adds='RoboJ adds',
        err='Errors that tell you the fix', errp='They show up on the phone, with the file and the line. Your last working version stays underneath.', erralt='The simulator saying that border-raduis is not supported and suggesting border-radius',
        test='Test without a phone', testp='Your tests tap, type and take photos on a phone in memory.',
        java='Up to Java 25, on both phones', javap='Records, sealed types and pattern matching work on iOS and Android. If you use something phones do not have, RoboJ gives you the line and an alternative.',
        box='Everything a first version needs',
        lists=[('Interface', ['Lists for thousands of rows', 'Forms, dialogs and calendar', 'Tabs, side menu and navigation', '62 icons and your own drawings']),
               ('Phone', ['Camera and gallery', 'Notifications and reminders', 'Maps and live location', 'SQLite, files and web requests']),
               ('Look', ['A strict subset of CSS', 'Automatic dark mode', 'Animations and transitions', 'Native keyboard and screen readers'])],
        end='Make your first app', endp='Four lines from here to a phone on your screen.', full='Read the guide',
        status='RoboJ is experimental: every change is opened on an iPhone simulator and an Android emulator, but it still needs testing on many real phones.',
        foot='MIT license. Not affiliated with RoboVM, MobiVM, Vaadin, Google or Apple.',
        guideh='Guide', contents='Contents', shut='Close', result='What this code shows', search='Search', app='my-app'),
    'es': dict(
        title='RoboJ: apps para iOS y Android en Java',
        description='Escribe una sola app en Java y mírala en tu escritorio mientras la haces. Funciona en iOS y Android. Soporta hasta Java 25.',
        guide='Guía', copy='Copiar', copied='Copiado', github='GitHub',
        h1='Una app en Java para iPhone y Android',
        lead='Escríbela una vez. Mírala en tu escritorio cada vez que guardas. Córrela en ambos teléfonos.',
        paste=dict(macOS='Pégalo en Terminal', Linux='Pégalo en tu terminal', Windows='Pégalo en PowerShell'),
        needs='Soporta hasta Java 25. Usa el JDK que ya tienes, desde la versión 21.', script='Leer el script',
        phones='La misma app de tienda en un iPhone en modo claro y en un Android en modo oscuro',
        live='Guardas, y el teléfono ya cambió', livep='Es una pantalla real, dibujada por el simulador después de cada línea. No hay que esperar un emulador.',
        hero='Un teléfono con la app que describe el código', replay='Repetir', saved='Guardado, teléfono actualizado', typing='Escribiendo',
        tour='Mira en qué se convierte tu código', tourp='Cada teléfono sale exactamente de los archivos que tiene al lado. Solo faltan los imports.',
        tabs=dict(layout='Estructura', state='Estado', camera='Cámara', dates='Fechas y avisos'),
        about=dict(layout='Un AppLayout y una lista. Pedidos y Ajustes son dos pantallas más, como Productos.',
                   state='El total y los botones siguen a los signals. No hay que refrescar nada a mano.',
                   camera='Así queda después de tocar Tomar foto.',
                   dates='Así queda después de tocar la fecha. El calendario habla el idioma del teléfono.'),
        wide='Las tabletas vienen incluidas', widep='AppLayout convierte sus pestañas en un menú lateral cuando hay espacio. El código no cambia.', widealt='La app de tienda en una tableta, con menú lateral',
        perm='Tú usas la cámara. RoboJ hace el papeleo.', permp='Lee tu código, declara cada permiso en ambos sistemas y lo pide la primera vez.', write='Tú escribes', adds='RoboJ agrega',
        err='Errores que te dicen la solución', errp='Salen en el teléfono, con el archivo y la línea. Tu última versión que funcionaba sigue debajo.', erralt='El simulador avisa que border-raduis no se soporta y sugiere border-radius',
        test='Prueba sin un teléfono', testp='Tus pruebas tocan, escriben y toman fotos en un teléfono en memoria.',
        java='Hasta Java 25, en ambos teléfonos', javap='Records, tipos sellados y patrones funcionan en iOS y Android. Si usas algo que los teléfonos no tienen, RoboJ te da la línea y una alternativa.',
        box='Todo lo que pide una primera versión',
        lists=[('Interfaz', ['Listas de miles de filas', 'Formularios, diálogos y calendario', 'Pestañas, menú lateral y navegación', '62 iconos y tus propios dibujos']),
               ('Teléfono', ['Cámara y galería', 'Notificaciones y recordatorios', 'Mapas y ubicación en vivo', 'SQLite, archivos y peticiones web']),
               ('Aspecto', ['Un subconjunto estricto de CSS', 'Modo oscuro automático', 'Animaciones y transiciones', 'Teclado nativo y lectores de pantalla'])],
        end='Haz tu primera app', endp='Cuatro líneas entre tú y un teléfono en tu pantalla.', full='Leer la guía',
        status='RoboJ es experimental: cada cambio se abre en un simulador de iPhone y un emulador de Android, pero falta probarlo en muchos teléfonos reales.',
        foot='Licencia MIT. Sin relación con RoboVM, MobiVM, Vaadin, Google ni Apple.',
        guideh='Guía', contents='Contenido', shut='Cerrar', result='Lo que muestra este código', search='Buscar', app='mi-app'),
}

PERMISSIONS = {
    'java': 'Camera.takePhoto(photo::set);\nLocation.get(place -> show(place));',
    'Info.plist': '<key>NSCameraUsageDescription</key>\n<string>Shop needs it to take photos.</string>\n<key>NSLocationWhenInUseUsageDescription</key>\n<string>Shop needs it to know where you are.</string>',
    'AndroidManifest.xml': '<uses-permission android:name="android.permission.ACCESS_COARSE_LOCATION" />\n<uses-permission android:name="android.permission.ACCESS_FINE_LOCATION" />',
}

MODERN = '''sealed interface State {}
record Loading() implements State {}
record Failed(String reason) implements State {}
record Ready(User user) implements State {}

new Dynamic(() -> switch (state.get()) {
    case Loading _ -> new Spinner();
    case Failed(var reason) -> new Text(reason);
    case Ready(var user) -> new Profile(user);
})'''

TEST = '''class ProductsTest {
    private final AppTester app = new AppTester(new Shop());

    void createsAProduct() {
        app.tap("Add product");
        app.tap("Name");
        app.type("Rice");
        app.tap("Save");
        assert app.shows("Rice");
    }
}'''

JAVA = 'public|private|protected|static|final|class|record|sealed|interface|implements|extends|new|return|switch|case|default|void|int|var|boolean|byte|assert|null|true|false|when'


def paint(code, language):
    """Minimal colors, without JavaScript."""
    if language not in ('java', 'css', 'bash', 'properties', 'xml'):
        return html.escape(code, quote=False)
    if language == 'java':
        rule = r'(?P<note>//[^\n]*)|(?P<str>"""(?:.*?)"""|"(?:\\.|[^"\\\n])*")|(?P<kw>\b(?:%s)\b)|(?P<type>\b[A-Z][A-Za-z]+\b)' % JAVA
    elif language == 'css':
        rule = r'(?P<note>/\*.*?\*/)|(?P<kw>--[\w-]+|@media|@keyframes)|(?P<type>[.:]?[A-Za-z][\w-]*(?=[^;{}]*\{))|(?P<str>#[0-9a-fA-F]{3,8}\b)'
    elif language == 'xml':
        rule = r'(?P<str>"[^"]*"|(?<=string>)[^<]+)|(?P<kw></?[\w-]+)'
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
<body data-copy="{t['copy']}" class="{name}">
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


def installer(lang, name):
    """The command for each system. site.js opens the visitor's own."""
    t = T[lang]
    tabs = ''.join(f'<button role="tab" id="{name}-{i}" aria-controls="{name}-p{i}" aria-selected="{str(i == 0).lower()}" tabindex="{-1 if i else 0}" data-os="{o}">{o}</button>' for i, o in enumerate(INSTALL))
    panes = ''.join(f'<div class="command" role="tabpanel" id="{name}-p{i}" aria-labelledby="{name}-{i}"{" hidden" if i else ""}><code>{html.escape(c)}</code>'
                    f'<div><span>{t["paste"][o]}</span><button type="button" class="take" data-done="{t["copied"]}">{t["copy"]}</button></div></div>' for i, (o, c) in enumerate(INSTALL.items()))
    return f'<div class="install"><div role="tablist">{tabs}</div>{panes}</div>'


def home(lang):
    t, up = T[lang], '../' if lang == 'es' else ''
    shot = lambda name, alt='', cls='', lazy=True, size=(866, 1784): f'<img src="{up}assets/shots/{name}.webp" width="{size[0]}" height="{size[1]}" alt="{alt}"{f" class={cls}" if cls else ""}{" loading=lazy" if lazy else ""}>'
    frames = ''.join(shot(f'hero-{lang}-{i}', t['hero'] if i == 4 else '', 'on' if i == 4 else '') for i in range(5))
    tabs = ''.join(f'<button role="tab" id="t-{k}" aria-controls="p-{k}" aria-selected="{str(i == 0).lower()}" tabindex="{0 if i == 0 else -1}">{v}</button>' for i, (k, v) in enumerate(t['tabs'].items()))
    panes = ''.join(
        f'<div class="pane" role="tabpanel" id="p-{k}" aria-labelledby="t-{k}"{"" if i == 0 else " hidden"}>'
        f'<div>{files(k, MAIN[k], lang)}<p class="about">{t["about"][k]}</p></div>'
        f'<div class="screen"><picture><source srcset="{up}assets/shots/{k}-{lang}-dark.webp" media="(prefers-color-scheme: dark)">{shot(f"{k}-{lang}", v)}</picture></div></div>'
        for i, (k, v) in enumerate(t['tabs'].items()))
    lists = ''.join(f'<div><h3>{name}</h3><ul>{"".join(f"<li>{x}</li>" for x in items)}</ul></div>' for name, items in t['lists'])
    added = ''.join(f'<figure><figcaption>{f}</figcaption><pre tabindex="0"><code>{paint(c, "xml")}</code></pre></figure>' for f, c in list(PERMISSIONS.items())[1:])
    return f'''<main>
<section class="hero"><div class="wrap">
  <div class="say">
    <h1>{t['h1']}</h1>
    <p>{t['lead']}</p>
    {installer(lang, 'top')}
    <p class="needs">{t['needs']} <a href="{REPO}/blob/main/docs/install.sh">{t['script']}</a></p>
  </div>
  <div class="phones">{shot(f'android-{lang}', '', 'back', False, (904, 1864))}{shot(f'iphone-{lang}', t['phones'], 'front', False)}</div>
</div></section>

<section class="wrap section">
  <h2>{t['live']}</h2>
  <p class="sub">{t['livep']}</p>
  <div class="stage" data-saved="{t['saved']}" data-typing="{t['typing']}">
    <div class="editor">{files('hero', 'Home', lang, typed(lang))}<div class="status"><span></span><button type="button" hidden>{t['replay']}</button></div></div>
    <div class="live">{frames}<b class="touch"></b></div>
  </div>
</section>

<section class="wrap section">
  <h2>{t['tour']}</h2>
  <p class="sub">{t['tourp']}</p>
  <div role="tablist" class="tabs">{tabs}</div>
  {panes}
</section>

<section class="wrap section mosaic">
  <div class="tile wide"><div><h2>{t['wide']}</h2><p>{t['widep']}</p></div>{shot(f'tablet-{lang}', t['widealt'], '', True, (1748, 2304))}</div>
  <div class="tile error"><h2>{t['err']}</h2><p>{t['errp']}</p>{shot(f'error-{lang}', t['erralt'])}</div>
  <div class="tile perm"><h2>{t['perm']}</h2><p>{t['permp']}</p>
    <figure><figcaption>{t['write']}</figcaption><pre tabindex="0"><code>{paint(PERMISSIONS['java'], 'java')}</code></pre></figure>
    <div class="adds"><b>{t['adds']}</b>{added}</div>
  </div>
</section>

<section class="modern"><div class="wrap">
  <div><h2>{t['java']}</h2><p>{t['javap']}</p></div>
  <pre tabindex="0"><code>{paint(MODERN, 'java')}</code></pre>
  <div><h2>{t['test']}</h2><p>{t['testp']}</p></div>
  <pre tabindex="0"><code>{paint(TEST, 'java')}</code></pre>
</div></section>

<section class="wrap section">
  <h2>{t['box']}</h2>
  <div class="lists">{lists}</div>
</section>

<section class="end"><div class="wrap">
  <div><h2>{t['end']}</h2><p>{t['endp']}</p><a class="button" href="guide/">{t['full']}</a></div>
  <div>{installer(lang, 'end')}
  <pre class="steps" tabindex="0"><code>roboj create {t['app']}
cd {t['app']}
roboj dev</code></pre></div>
  <p class="status-note">{t['status']}</p>
</div></section>
</main>'''


def slug(s):
    s = unicodedata.normalize('NFD', s.lower())
    return re.sub(r'[^a-z0-9]+', '-', ''.join(c for c in s if not unicodedata.combining(c))).strip('-')


FENCE = re.compile(r'^```([\w=]*)\n(.*?)^```$', re.S | re.M)


def guide_source(lang):
    """The guide's text. The code is written once, in English; ```= in another language takes the block in the same place."""
    english = (HERE / 'guide.en.md').read_text()
    if lang == 'en':
        return words(english, lang)
    blocks = [m.group() for m in FENCE.finditer(english)]
    text = (HERE / f'guide.{lang}.md').read_text()
    mine = FENCE.findall(text)
    assert len(mine) == len(blocks), f'guide.{lang}.md has {len(mine)} blocks and the English one {len(blocks)}'
    left = iter(blocks)
    return words(FENCE.sub(lambda m: (lambda b: b if m.group(1) == '=' else m.group())(next(left)), text), lang)


def sample(name, lang):
    """A complete screen: its two files and the picture the simulator draws from them."""
    up = '../../' if lang == 'es' else '../'
    shot = f'{up}assets/shots/{name}-{lang}'
    main = next((HERE / 'samples' / name).glob('*.java')).stem
    return (f'<div class="sample">{files(name, main, lang)}<div class="view"><picture><source srcset="{shot}-dark.webp" media="(prefers-color-scheme: dark)">'
            f'<img src="{shot}.webp" width="866" height="1784" loading="lazy" alt="{T[lang]["result"]}"></picture></div></div>')


def guide(lang):
    t = T[lang]
    links, sections = [], []
    for part in re.split(r'^(?=##? )', guide_source(lang), flags=re.M):
        if not part.strip():
            continue
        title, text = part.lstrip('# ').split('\n', 1)
        if part.startswith('# '):
            links.append(f'<b>{title}</b>')
            sections.append(f'<p class="part">{title}</p>')
            continue
        blocks = []

        def keep(m):
            code = m.group(2).rstrip('\n')
            blocks.append(sample(code, lang) if m.group(1) == 'sample' else block(code, m.group(1)))
            return f'\n\nBLOCK{len(blocks) - 1}END\n\n'
        text = FENCE.sub(keep, text)
        body = markdown.markdown(text, extensions=['tables'])
        body = re.sub(r'<h3>(.*?)</h3>', lambda m: f'<h3 id="{slug(title)}-{slug(m.group(1))}">{m.group(1)}</h3>', body)
        body = re.sub(r'<p>BLOCK(\d+)END</p>', lambda m: blocks[int(m.group(1))], body)
        links.append(f'<a href="#{slug(title)}">{title}</a>')
        sections.append(f'<section id="{slug(title)}"><h2>{title}</h2>{body}</section>')
    return f'''<main class="wrap docs">
<button type="button" class="contents" aria-expanded="false" aria-controls="contents"><svg viewBox="0 0 24 24" aria-hidden="true"><path d="M4 6h16M4 12h16M4 18h10"/></svg><span>{t['contents']}</span><i></i></button>
<aside class="toc" id="contents"><button type="button" class="shut" aria-label="{t['shut']}"><svg viewBox="0 0 24 24" aria-hidden="true"><path d="M6 6l12 12M18 6L6 18"/></svg></button><input type="search" placeholder="{t['search']}" aria-label="{t['search']}"><nav aria-label="{t['guideh']}">{''.join(links)}</nav></aside>
<article><h1>{t['guideh']}</h1>{''.join(sections)}</article>
</main>'''


for lang in T:
    root = DOCS if lang == 'en' else DOCS / 'es'
    base = 0 if lang == 'en' else 1
    (root / 'guide').mkdir(parents=True, exist_ok=True)
    (root / 'index.html').write_text(page(lang, 'home', home(lang), base))
    (root / 'guide/index.html').write_text(page(lang, 'guide', guide(lang), base + 1))
(DOCS / 'assets/icon.svg').write_text(MARK.replace('<svg ', '<svg xmlns="http://www.w3.org/2000/svg" '))
