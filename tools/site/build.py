"""Genera docs/ (inglés) y docs/es/ (español). Uso: pip install markdown && python3 tools/site/build.py"""
import html, pathlib, re, unicodedata
import markdown

HERE = pathlib.Path(__file__).parent
DOCS = HERE.parent.parent / 'docs'
REPO = 'https://github.com/zerh/roboj'
MARK = '<svg viewBox="0 0 24 24" aria-hidden="true"><rect width="24" height="24" rx="6" fill="#006af5"/><path d="M14 7v7a3.5 3.5 0 0 1-7 0" fill="none" stroke="#fff" stroke-width="2.2" stroke-linecap="round"/><circle cx="17.4" cy="7" r="1.4" fill="#fff"/></svg>'

CODE = {
    'layout': '''public class MainLayout extends AppLayout {
    public MainLayout() {
        title("%(shop)s");
        item("%(products)s", Icon.BOX, ProductsScreen::new);
        item("%(orders)s", Icon.CART, OrdersScreen::new);
        item("%(settings)s", Icon.SETTINGS, SettingsScreen::new);
    }
}''',
    'camera': '''private final Signal<Photo> photo = signal(null);

add(
    new Image(photo, "%(photo)s"),
    new Button(Icon.CAMERA, "%(addphoto)s",
        () -> Camera.takePhoto(photo::set)),
    new TextField("%(name)s").bind(name),
    new Select<>("%(category)s", categories).bind(category)
);''',
    'dates': '''private final Signal<LocalDate> date = signal(null);

add(
    new DatePicker("%(date)s").bind(date),
    new Button(Icon.BELL, "%(remind)s", () ->
        Notifications.after(Duration.ofHours(2),
            "%(shop)s", "%(pending)s"))
);''',
    'dark': ''':root { --primary: #006af5; }

@media (prefers-color-scheme: dark) {
  :root { --primary: #3d8bff; }
}

.card {
  background: var(--surface);
  border-radius: 12;
  transition: transform 140ms ease-out;
}
.card:active { transform: scale(0.98); }''',
}
SHOTS = {'layout': 'products', 'camera': 'form', 'dates': 'calendar', 'dark': 'dark'}

T = {
    'en': dict(
        title='RoboJ: iOS and Android apps in Java 25',
        description='Write one app in Java 25 and see it on your desktop as you type. Runs on iOS and Android.',
        guide='Guide', copy='Copy', start='Get started', github='View on GitHub',
        h1='iOS and Android apps, in <em>Java</em>.',
        lead='One codebase in Java 25. Save, and see it on your desktop.',
        video='A shop app made with RoboJ: adding a product with its photo, choosing a date and switching to dark mode',
        tour='A few lines, a real screen', tourp='These are the actual code and screens of the example app.',
        tabs=dict(layout='Structure', camera='Camera', dates='Dates and alerts', dark='Styles'),
        words=dict(shop='My shop', products='Products', orders='Orders', settings='Settings', photo='Product photo', addphoto='Add photo', name='Name', category='Category', date='Delivery', remind='Remind me', pending='Time to restock'),
        nots='What you skip',
        list=[('Android Studio to see your app', 'A desktop phone reloads in under a second and keeps your place.'),
              ('Permission files', 'Use the camera and RoboJ declares the permission and asks for it.'),
              ('A second language', 'Records, sealed types and pattern matching from Java 25, on both phones.'),
              ('Guessing at style errors', 'Unsupported CSS tells you the line and suggests a fix.'),
              ('Two versions of each screen', 'The same components draw on iOS, Android and your desktop.')],
        try_='Try it', tryp='You need JDK 25. The first run takes a few seconds.',
        status='RoboJ is experimental. Every change is built for both platforms and opened in their simulators.',
        foot='MIT license. Not affiliated with RoboVM, MobiVM, Vaadin, Google or Apple.',
        guideh='Guide', search='Search'),
    'es': dict(
        title='RoboJ: apps para iOS y Android en Java 25',
        description='Escribe una sola app en Java 25 y mírala en tu escritorio mientras la haces. Funciona en iOS y Android.',
        guide='Guía', copy='Copiar', start='Empezar', github='Ver en GitHub',
        h1='Apps para iOS y Android, en <em>Java</em>.',
        lead='Un solo código en Java 25. Guardas y lo ves en tu escritorio.',
        video='Una app de tienda hecha con RoboJ: se agrega un producto con su foto, se elige una fecha y se activa el modo oscuro',
        tour='Pocas líneas, una pantalla real', tourp='Este es el código y estas son las pantallas de la app de ejemplo.',
        tabs=dict(layout='Estructura', camera='Cámara', dates='Fechas y avisos', dark='Estilos'),
        words=dict(shop='Mi tienda', products='Productos', orders='Pedidos', settings='Ajustes', photo='Foto del producto', addphoto='Agregar foto', name='Nombre', category='Categoría', date='Entrega', remind='Recordarme', pending='Hora de reponer'),
        nots='Lo que te ahorras',
        list=[('Android Studio para ver tu app', 'Un teléfono de escritorio se recarga en menos de un segundo y conserva dónde estabas.'),
              ('Archivos de permisos', 'Usas la cámara, y RoboJ declara el permiso y lo pide.'),
              ('Un segundo lenguaje', 'Records, tipos sellados y patrones de Java 25, en ambos teléfonos.'),
              ('Adivinar errores de estilo', 'El CSS que no se soporta dice en qué línea está y sugiere cómo corregirlo.'),
              ('Dos versiones de cada pantalla', 'Los mismos componentes se dibujan en iOS, en Android y en tu escritorio.')],
        try_='Pruébalo', tryp='Necesitas el JDK 25. La primera vez tarda unos segundos.',
        status='RoboJ es experimental. Cada cambio se compila para ambas plataformas y se abre en sus simuladores.',
        foot='Licencia MIT. Sin relación con RoboVM, MobiVM, Vaadin, Google ni Apple.',
        guideh='Guía', search='Buscar'),
}

JAVA = 'public|private|protected|static|final|class|record|sealed|interface|implements|extends|new|return|switch|case|default|void|int|var|boolean|byte|assert|null|true|false|when'


def paint(code, language):
    """Colores mínimos, sin JavaScript."""
    if language not in ('java', 'css', 'bash', 'properties'):
        return html.escape(code, quote=False)
    if language == 'java':
        rule = r'(?P<note>//[^\n]*)|(?P<str>"(?:\\.|[^"\\\n])*")|(?P<kw>\b(?:%s)\b)|(?P<type>\b[A-Z][A-Za-z]+\b)' % JAVA
    elif language == 'css':
        rule = r'(?P<note>/\*.*?\*/)|(?P<kw>--[\w-]+|@media)|(?P<type>[.:][a-z][\w-]*(?=[^;{}]*\{))|(?P<str>#[0-9a-fA-F]{3,8}\b)'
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


def home(lang):
    t, up = T[lang], '../' if lang == 'es' else ''
    tabs = ''.join(f'<button role="tab" id="t-{k}" aria-controls="p-{k}" aria-selected="{str(i == 0).lower()}" tabindex="{0 if i == 0 else -1}">{v}</button>' for i, (k, v) in enumerate(t['tabs'].items()))
    panes = ''.join(
        f'<div class="pane" role="tabpanel" id="p-{k}" aria-labelledby="t-{k}"{"" if i == 0 else " hidden"}>{block(CODE[k] % t["words"] if k != "dark" else CODE[k], "css" if k == "dark" else "java")}'
        f'<img src="{up}assets/{SHOTS[k]}-{lang}.png" width="420" height="880" loading="lazy" alt="{v}"></div>'
        for i, (k, v) in enumerate(t['tabs'].items()))
    nots = ''.join(f'<div><dt>{a}</dt><dd>{b}</dd></div>' for a, b in t['list'])
    example = 'git clone https://github.com/zerh/roboj\ncd roboj\n./roboj create my-app\ncd my-app\n./roboj dev'.replace('my-app', 'mi-app' if lang == 'es' else 'my-app')
    return f'''<main>
<section class="wrap hero">
  <div>
    <h1>{t['h1']}</h1>
    <p class="lead">{t['lead']}</p>
    <div class="actions"><a class="button" href="guide/">{t['start']}</a><a href="{REPO}">{t['github']}</a></div>
  </div>
  <video class="phone" src="{up}assets/demo-{lang}.mp4" poster="{up}assets/products-{lang}.png" width="420" height="880" autoplay muted loop playsinline aria-label="{t['video']}"></video>
</section>
<section class="wrap section">
  <h2>{t['tour']}</h2>
  <p>{t['tourp']}</p>
  <div class="tour"><div role="tablist">{tabs}</div>{panes}</div>
</section>
<section class="wrap section">
  <h2>{t['nots']}</h2>
  <dl class="nots">{nots}</dl>
</section>
<section class="wrap section">
  <h2>{t['try_']}</h2>
  <p>{t['tryp']}</p>
  {block(example, 'bash')}
  <p style="margin: 20px 0 0">{t['status']}</p>
</section>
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
