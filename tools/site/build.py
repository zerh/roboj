"""Generates docs/ (English) and docs/es/ (Spanish). Usage: pip install markdown && python3 tools/site/build.py"""
import html, pathlib, re, unicodedata
import markdown
import pieces

HERE = pathlib.Path(__file__).parent
DOCS = HERE.parent.parent / 'docs'
REPO = 'https://github.com/zerh/roboj'
MARK = ('<svg viewBox="0 0 24 24" aria-hidden="true"><rect width="24" height="24" rx="6" fill="#006af5"/>'
        '<path d="M5.75 18.4V9.65A3.75 3.75 0 0 1 9.5 5.9h3.75M18.25 9.96v4.69a3.75 3.75 0 0 1-3.75 3.75h-3.75" fill="none" stroke="#fff" stroke-width="2.5" stroke-linecap="round"/>'
        '<circle cx="18.25" cy="5.9" r="1.56" fill="#fff"/><g class="eyes"><circle cx="9.5" cy="12.15" r="1.25" fill="#fff"/><circle cx="14.5" cy="12.15" r="1.25" fill="#fff"/></g></svg>')
# In a browser tab the eyes would blur into the head, so the icon drops them there
TINY = '<style>@media (max-width: 20px) { .eyes { display: none } }</style>'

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
        guide='Guide', examples='Examples', exh='Thirteen screens to start from', exp='Tap one to see its Java and its CSS. Copy both, change the names, and it is yours. Every picture is drawn by the simulator from the code next to it.', learn='What to look at', exgo='See the examples', plain='Without styles', styled='With these', copy='Copy', copied='Copied', github='GitHub',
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
        lists=[('Interface', ['Lists for thousands of rows', 'Forms, dialogs and calendar', 'Tabs, side menu and navigation', '68 icons and your own drawings']),
               ('Phone', ['Camera and gallery', 'Notifications and reminders', 'Maps and live location', 'Sound, video, SQLite and files']),
               ('Look', ['A strict subset of CSS', 'Automatic dark mode', 'Animations and transitions', 'Native keyboard and screen readers'])],
        end='Make your first app', endp='Four lines from here to a phone on your screen.', full='Read the guide',
        status='RoboJ is experimental: every change is opened on an iPhone simulator and an Android emulator, but it still needs testing on many real phones.',
        foot='MIT license. Not affiliated with RoboVM, MobiVM, Vaadin, Google or Apple.',
        guideh='Guide', parts='Components', others='Other components', contents='Contents', shut='Close', result='What this code shows', search='Search', app='my-app'),
    'es': dict(
        title='RoboJ: apps para iOS y Android en Java',
        description='Escribe una sola app en Java y mírala en tu escritorio mientras la haces. Funciona en iOS y Android. Soporta hasta Java 25.',
        guide='Guía', examples='Ejemplos', exh='Trece pantallas para empezar', exp='Toca una para ver su Java y su CSS. Copia los dos, cambia los nombres y es tuya. Cada imagen la dibuja el simulador con el código que tiene al lado.', learn='En qué fijarse', exgo='Ver los ejemplos', plain='Sin estilos', styled='Con estos', copy='Copiar', copied='Copiado', github='GitHub',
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
        lists=[('Interfaz', ['Listas de miles de filas', 'Formularios, diálogos y calendario', 'Pestañas, menú lateral y navegación', '68 iconos y tus propios dibujos']),
               ('Teléfono', ['Cámara y galería', 'Notificaciones y recordatorios', 'Mapas y ubicación en vivo', 'Sonido, video, SQLite y archivos']),
               ('Aspecto', ['Un subconjunto estricto de CSS', 'Modo oscuro automático', 'Animaciones y transiciones', 'Teclado nativo y lectores de pantalla'])],
        end='Haz tu primera app', endp='Cuatro líneas entre tú y un teléfono en tu pantalla.', full='Leer la guía',
        status='RoboJ es experimental: cada cambio se abre en un simulador de iPhone y un emulador de Android, pero falta probarlo en muchos teléfonos reales.',
        foot='Licencia MIT. Sin relación con RoboVM, MobiVM, Vaadin, Google ni Apple.',
        guideh='Guía', parts='Componentes', others='Otros componentes', contents='Contenido', shut='Cerrar', result='Lo que muestra este código', search='Buscar', app='mi-app'),
}

EXAMPLES = {
    'cards': dict(en=('Product cards', 'Rounded corners, a soft shadow, and a card that sinks a little under the finger.', 'The shadow has a lot of blur and little opacity: that is what makes it look light. <code>:active</code> with <code>transition</code> makes the touch feel alive.'),
                  es=('Tarjetas de productos', 'Esquinas redondas, una sombra suave y una tarjeta que se hunde un poco bajo el dedo.', 'La sombra tiene mucho desenfoque y poca opacidad: eso la hace ver ligera. <code>:active</code> con <code>transition</code> hace que el toque se sienta vivo.')),
    'labels': dict(en=('Status labels', 'Paid, pending or overdue, at a glance.', 'One class has the shape and another the color. To add a new status you only write one line of CSS.'),
                   es=('Etiquetas de estado', 'Pagada, pendiente o vencida, de un vistazo.', 'Una clase tiene la forma y otra el color. Para agregar un estado nuevo solo escribes una línea de CSS.')),
    'inbox': dict(en=('List of messages', 'Round avatars, one line of text and a counter. A row is swiped to delete it or archive it.', 'The avatar is a <code>Column</code> with a letter in the center. <code>maxLines(1)</code> cuts a long message with an ellipsis.'),
                  es=('Lista de mensajes', 'Avatares redondos, una línea de texto y un contador. Una fila se desliza para borrarla o archivarla.', 'El avatar es una <code>Column</code> con una letra en el centro. <code>maxLines(1)</code> corta un mensaje largo con puntos suspensivos.')),
    'chat': dict(en=('Chat', 'Bubbles on each side, and the field at the bottom. The keyboard lifts it by itself.', 'The list has <code>grow()</code>, so it takes all the space the bottom row leaves. <code>max-width</code> keeps the bubbles from touching both edges.'),
                 es=('Chat', 'Burbujas a cada lado y el campo abajo. El teclado lo sube solo.', 'La lista tiene <code>grow()</code>, así que toma todo el espacio que deja la fila de abajo. <code>max-width</code> evita que las burbujas toquen los dos bordes.')),
    'signin': dict(en=('Sign in', 'Everything centered, and a button that waits until there is something to send.', 'Written with its name, <code>TextField</code> changes every field of the app. <code>enabled</code> follows the signals.'),
                   es=('Inicio de sesión', 'Todo centrado, y un botón que espera hasta que haya algo que enviar.', 'Escrito con su nombre, <code>TextField</code> cambia todos los campos de la app. <code>enabled</code> sigue a los signals.')),
    'profile': dict(en=('Profile', 'A cover, a round photo between the two halves, and the numbers in a row.', 'A negative <code>margin</code> puts one component over another. For a real photo, use an <code>Image</code> with the same <code>.photo</code>.'),
                    es=('Perfil', 'Una portada, una foto redonda entre las dos mitades y los números en fila.', 'Un <code>margin</code> negativo pone un componente encima de otro. Para una foto real, usa un <code>Image</code> con la misma <code>.photo</code>.')),
    'prices': dict(en=('Plans and prices', 'Tap one to choose it, and the button says which.', '<code>addClass("chosen", () -> ...)</code> puts the class on and takes it off by itself. <code>spring</code> gives it a small bounce.'),
                   es=('Planes y precios', 'Toca uno para elegirlo, y el botón dice cuál.', '<code>addClass("chosen", () -> ...)</code> pone y quita la clase por su cuenta. <code>spring</code> le da un pequeño rebote.')),
    'summary': dict(en=('Summary of the day', 'One big number and four small ones.', 'The two cards of each row have <code>grow()</code>, so they share the width. The same color with 15% opacity makes the background of each icon.'),
                    es=('Resumen del día', 'Un número grande y cuatro pequeños.', 'Las dos tarjetas de cada fila tienen <code>grow()</code>, así que se reparten el ancho. El mismo color con 15% de opacidad hace el fondo de cada icono.')),
    'explore': dict(en=('Explore', 'Categories and cards that move sideways, and pulling down to refresh.', '<code>ScrollRow</code> scrolls to the sides, and <code>snap()</code> stops with a card at the edge. <code>aspect-ratio</code> gives every photo the same shape.'),
                    es=('Explorar', 'Categorías y tarjetas que se mueven de lado, y tirar hacia abajo para actualizar.', '<code>ScrollRow</code> se desplaza hacia los lados, y <code>snap()</code> se detiene con una tarjeta en el borde. <code>aspect-ratio</code> da a todas las fotos la misma forma.')),
    'booking': dict(en=('Booking', 'Day, time, how many people and a price range.', 'Two signals make a <code>Slider</code> a range. The clock uses 12 or 24 hours like each phone.'),
                    es=('Reserva', 'Día, hora, cuántas personas y un rango de precio.', 'Dos signals convierten un <code>Slider</code> en un rango. El reloj usa 12 o 24 horas, como cada teléfono.')),
    'player': dict(en=('Music player', 'A cover, a bar that follows the song and its buttons. It goes on with the phone locked.', 'The state of the <code>Player</code> are signals: the bar and the button follow it without any extra code.'),
                   es=('Reproductor de música', 'Una portada, una barra que sigue la canción y sus botones. Sigue sonando con el teléfono bloqueado.', 'El estado del <code>Player</code> son signals: la barra y el botón lo siguen sin código extra.')),
    'floating': dict(en=('Floating button', 'Round buttons above, and one that stays over the list.', '<code>Stack</code> puts the button over the list, and <code>Place</code> says in which corner. The list has <code>padding</code> at the end, so the last note is never hidden.'),
                     es=('Botón flotante', 'Botones redondos arriba, y uno que se queda sobre la lista.', '<code>Stack</code> pone el botón sobre la lista, y <code>Place</code> dice en qué esquina. La lista tiene <code>padding</code> al final, así la última nota nunca queda tapada.')),
    'motion': dict(en=('Animations', 'A heartbeat, someone writing, syncing, a bell and content that is loading.', 'Each one is a <code>@keyframes</code> of one line. If the user turned on reduced motion on the phone, they do not play.'),
                   es=('Animaciones', 'Un latido, alguien escribiendo, sincronizar, una campana y contenido que está cargando.', 'Cada una es un <code>@keyframes</code> de una línea. Si el usuario activó la reducción de movimiento en su teléfono, no se reproducen.')),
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
    if language not in ('java', 'css', 'bash', 'properties', 'xml', 'html'):
        return html.escape(code, quote=False)
    if language == 'java':
        rule = r'(?P<note>//[^\n]*)|(?P<str>"""(?:.*?)"""|"(?:\\.|[^"\\\n])*")|(?P<kw>\b(?:%s)\b)|(?P<type>\b[A-Z][A-Za-z]+\b)' % JAVA
    elif language == 'css':
        rule = r'(?P<note>/\*.*?\*/)|(?P<kw>--[\w-]+|@media|@keyframes)|(?P<type>[.:]?[A-Za-z][\w-]*(?=[^;{}]*\{))|(?P<str>#[0-9a-fA-F]{3,8}\b)'
    elif language in ('xml', 'html'):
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


def page(lang, name, body, depth, title=None):
    t, up = T[lang], '../' * depth
    here = '' if name == 'home' else name + '/'
    en, es = up + here, up + 'es/' + here
    home = up + ('es/' if lang == 'es' else '')
    title = f'{title} · RoboJ' if title else t['title'] if name == 'home' else f"{t['guideh' if name == 'guide' else 'examples']} · RoboJ"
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
<body data-copy="{t['copy']}" class="{'guide' if name.startswith('components/') else name}">
<header class="bar"><nav>
  <a class="brand" href="{home or './'}">{MARK}RoboJ</a>
  <a href="{home}guide/"{current(name == 'guide' or name.startswith('components/'))}>{t['guide']}</a>
  <a href="{home}examples/"{current(name == 'examples')}>{t['examples']}</a>
  <a class="code" href="{REPO}">GitHub</a>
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
    return panel(key, [(main + '.java', java or paint(source(main + '.java'), 'java')), ('styles.css', paint(source('styles.css'), 'css'))])


def panel(key, codes):
    """Files with a tab for each one."""
    tabs = ''.join(f'<button role="tab" id="{key}-t{i}" aria-controls="{key}-f{i}" aria-selected="{str(i == 0).lower()}" tabindex="{-i}">{name}</button>' for i, (name, _) in enumerate(codes))
    panes = ''.join(f'<div class="block" role="tabpanel" id="{key}-f{i}" aria-labelledby="{key}-t{i}"{" hidden" if i else ""}><pre tabindex="0"><code>{code}</code></pre></div>' for i, (_, code) in enumerate(codes))
    return f'<div class="files"><div class="names" role="tablist">{tabs}</div>{panes}</div>'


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
  <div><h2>{t['end']}</h2><p>{t['endp']}</p><a class="button" href="guide/">{t['full']}</a> <a class="also" href="examples/">{t['exgo']}</a></div>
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


FENCE = pieces.FENCE


def read(name, lang):
    """A text of the site. The code is written once, in English; ```= in another language takes the block in the same place."""
    english = (HERE / f'{name}.en.md').read_text()
    if lang == 'en':
        return words(english, lang)
    blocks = [m.group() for m in FENCE.finditer(english)]
    text = (HERE / f'{name}.{lang}.md').read_text()
    mine = FENCE.findall(text)
    assert len(mine) == len(blocks), f'{name}.{lang}.md has {len(mine)} blocks and the English one {len(blocks)}'
    left = iter(blocks)
    return words(FENCE.sub(lambda m: (lambda b: b if m.group(1) == '=' else m.group())(next(left)), text), lang)


def split(text, titles):
    """The parts that begin with a title. A # that opens a line of code is not one."""
    text = FENCE.sub(lambda m: re.sub(r'^#', '\0#', m.group(), flags=re.M), text)
    return [p for p in re.split(rf'^(?={titles} )', text, flags=re.M) if p.strip()]


def render(text, lang, root):
    """From markdown to HTML. {root} goes from this page to the first one of its language."""
    up, blocks = root + ('../' if lang == 'es' else ''), []

    def keep(m):
        kind, code = m.group(4), (m.group(2) or m.group(5) or '').rstrip('\n').replace('\0', '')
        if m.group(1):
            blocks.append(piece(m.group(1).removeprefix('piece_'), code, (m.group(3) or '').replace('\0', ''), lang, up))
        else:
            blocks.append(sample(code, lang, up) if kind == 'sample' else before(code, lang) if kind == 'before' else block(code, kind.split('=')[0]))
        return f'\n\nBLOCK{len(blocks) - 1}END\n\n'
    body = markdown.markdown(pieces.WITH_STYLES.sub(keep, text), extensions=['tables'])
    body = re.sub(r'<p>BLOCK(\d+)END</p>', lambda m: blocks[int(m.group(1))], body)
    return body.replace('href="/', f'href="{root}')


def piece(name, java, css, lang, up):
    """A few lines of code next to the part of the phone that shows them."""
    shot = f'{up}assets/shots/piece-{name}-{lang}'
    codes = [('Java', paint(java, 'java'))] + ([('styles.css', paint(css.rstrip('\n'), 'css'))] if css else [])
    return (f'<div class="sample piece{" low" if name in pieces.LOW else ""}">{panel("piece-" + name, codes)}<div class="view"><picture><source srcset="{shot}-dark.webp" media="(prefers-color-scheme: dark)">'
            f'<img src="{shot}.webp" width="866" height="1784" loading="lazy" alt="{T[lang]["result"]}"></picture></div></div>')


class Part:
    """One of the components. Its first line has its name, how it is written, what it does and what it is useful for."""
    def __init__(self, text, key):
        head, self.body = text.lstrip('# ').split('\n', 1)
        self.name, self.written, self.about, self.useful = head.split(' | ')
        self.key = key


def components(lang):
    """Their keys are the English names, so links are the same in both languages."""
    keys = [slug(p.lstrip('# ').split(' | ')[0]) for p in split(read('components', 'en'), '##')]
    return [Part(text, key) for text, key in zip(split(read('components', lang), '##'), keys, strict=True)]


def linked(text, lang, root, inside):
    """[ListView](@listview) goes to its page, and (#lists) to a section of the guide."""
    def to(m):
        assert m.group(1) in KEYS, m.group(1)
        return f']({root}components/{m.group(1)}/{m.group(2) or ""})'
    return re.sub(r'\]\(@([\w-]+)(#[\w-]+)?\)', to, text if inside else text.replace('](#', f']({root}guide/#'))


def shelf(lang):
    """The table of the components. Each row goes to its page."""
    rows = []
    for p in components(lang):
        written = re.sub('`(.*?)`', lambda m: f'<code>{html.escape(m.group(1))}</code>', p.written)
        # What its page talks about, for the search of the guide.
        words_ = ' '.join(re.findall(r'^### (.*)', p.body, re.M) + sorted(set(re.findall(r'\b[a-z]\w*(?=\()|[a-z]+-[a-z]+', re.sub(FENCE, '', p.body)))))
        rows.append(f'<tr data-words="{html.escape(words_)}"><td><a href="../components/{p.key}/">{written}</a></td><td>{p.about}<small>{p.useful}</small></td></tr>')
    return f'<table class="shelf"><tbody>{"".join(rows)}</tbody></table>'


def component(p, lang):
    """The page of a component that has a lot to tell."""
    t, root = T[lang], '../../'
    short, long = re.split(r'(?=^### )', p.body, maxsplit=1, flags=re.M)
    links, sections = [], []
    for part in split(linked(long, lang, root, False), '###'):
        title, text = part.lstrip('# ').split('\n', 1)
        links.append(f'<a href="#{slug(title)}">{title}</a>')
        sections.append(f'<section id="{slug(title)}"><h2>{title}</h2>{render(text, lang, root)}</section>')
    others = ''.join(f'<a href="../{o.key}/">{o.name}</a>' for o in components(lang) if o.key != p.key)
    return frame(lang, f'<b>{p.name}</b>{"".join(links)}<b>{t["others"]}</b>{others}', f'''<p class="up"><a href="{root}guide/#{slug(t['parts'])}">{t['parts']}</a></p>
<h1>{p.name}</h1><p class="lead">{p.about}.</p>{render(linked(short, lang, root, False), lang, root)}{''.join(sections)}''')


def frame(lang, links, article, search=''):
    """A page with its contents at the left."""
    t = T[lang]
    return f'''<main class="wrap docs">
<button type="button" class="contents" aria-expanded="false" aria-controls="contents"><svg viewBox="0 0 24 24" aria-hidden="true"><path d="M4 6h16M4 12h16M4 18h10"/></svg><span>{t['contents']}</span><i></i></button>
<aside class="toc" id="contents"><button type="button" class="shut" aria-label="{t['shut']}"><svg viewBox="0 0 24 24" aria-hidden="true"><path d="M6 6l12 12M18 6L6 18"/></svg></button>{search}<nav aria-label="{t['contents']}">{links}</nav></aside>
<article>{article}</article>
</main>'''


def sample(name, lang, up):
    """A complete screen: its two files and the picture the simulator draws from them."""
    shot = f'{up}assets/shots/{name}-{lang}'
    main = next((HERE / 'samples' / name).glob('*.java')).stem
    return (f'<div class="sample">{files(name, main, lang)}<div class="view"><picture><source srcset="{shot}-dark.webp" media="(prefers-color-scheme: dark)">'
            f'<img src="{shot}.webp" width="866" height="1784" loading="lazy" alt="{T[lang]["result"]}"></picture></div></div>')


def before(name, lang):
    """The same screen without its styles and with them."""
    up, t = '../../' if lang == 'es' else '../', T[lang]
    phone = lambda key, say: (f'<figure><div class="view"><picture><source srcset="{up}assets/shots/{key}-{lang}-dark.webp" media="(prefers-color-scheme: dark)">'
                              f'<img src="{up}assets/shots/{key}-{lang}.webp" width="866" height="1784" loading="lazy" alt=""></picture></div><figcaption>{say}</figcaption></figure>')
    return f'<div class="before">{phone(name + "-plain", t["plain"])}{phone(name, t["styled"])}</div>'


def examples(lang):
    t, up = T[lang], '../../' if lang == 'es' else '../'
    thumbs, sections = [], []
    for key, texts in EXAMPLES.items():
        title, about, learn = texts[lang]
        shot = f'{up}assets/shots/{key}-{lang}'
        still = f'<source srcset="{shot}-dark.webp" media="(prefers-color-scheme: dark)">'
        moving = ''
        if key == 'motion':
            calm = '(prefers-reduced-motion: no-preference)'
            moving = f'<source srcset="{shot}-dark-moving.webp" media="{calm} and (prefers-color-scheme: dark)"><source srcset="{shot}-moving.webp" media="{calm}">'
        img = lambda alt, more='': f'<picture>{more}{still}<img src="{shot}.webp" width="866" height="1784" loading="lazy" alt="{alt}"></picture>'
        thumbs.append(f'<a href="#{key}"><span class="view">{img("")}</span><b>{title}</b></a>')
        main = next((HERE / 'samples' / key).glob('*.java')).stem
        sections.append(f'<section id="{key}"><h2>{title}</h2><p>{about}</p><div class="sample">{files(key, main, lang)}<div class="view">{img(title, moving)}</div></div>'
                        f'<p class="learn"><b>{t["learn"]}:</b> {learn}</p></section>')
    return f'<main class="wrap gallery"><h1>{t["exh"]}</h1><p class="lead">{t["exp"]}</p><nav class="thumbs" aria-label="{t["examples"]}">{"".join(thumbs)}</nav>{"".join(sections)}</main>'


def guide(lang):
    t = T[lang]
    links, sections = [], []
    for part in split(read('guide', lang), '##?'):
        title, text = part.lstrip('# ').split('\n', 1)
        if part.startswith('# '):
            links.append(f'<b>{title}</b>')
            sections.append(f'<p class="part">{title}</p>')
            continue
        body = render(linked(text, lang, '../', True), lang, '../')
        body = re.sub(r'<h3>(.*?)</h3>', lambda m: f'<h3 id="{slug(title)}-{slug(m.group(1))}">{m.group(1)}</h3>', body)
        body = body.replace('<p>COMPONENTS</p>', shelf(lang))
        links.append(f'<a href="#{slug(title)}">{title}</a>')
        sections.append(f'<section id="{slug(title)}"><h2>{title}</h2>{body}</section>')
    search = f'<input type="search" placeholder="{t["search"]}" aria-label="{t["search"]}">'
    return frame(lang, ''.join(links), f'<h1>{t["guideh"]}</h1>{"".join(sections)}', search)


KEYS = {p.key for p in components('en')}
for lang in T:
    root = DOCS if lang == 'en' else DOCS / 'es'
    base = 0 if lang == 'en' else 1
    (root / 'guide').mkdir(parents=True, exist_ok=True)
    (root / 'index.html').write_text(page(lang, 'home', home(lang), base))
    (root / 'guide/index.html').write_text(page(lang, 'guide', guide(lang), base + 1))
    for p in components(lang):
        (root / 'components' / p.key).mkdir(parents=True, exist_ok=True)
        (root / 'components' / p.key / 'index.html').write_text(page(lang, f'components/{p.key}', component(p, lang), base + 2, p.name))
    (root / 'examples').mkdir(exist_ok=True)
    (root / 'examples/index.html').write_text(page(lang, 'examples', examples(lang), base + 1))
(DOCS / 'assets/icon.svg').write_text(MARK.replace('<svg ', '<svg xmlns="http://www.w3.org/2000/svg" ').replace('<rect', TINY + '<rect', 1))
