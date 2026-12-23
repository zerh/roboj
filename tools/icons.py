"""Genera core/src/roboj/ui/Icon.java desde lucide-static. Uso: python3 tools/icons.py carpeta/icons"""
import re, sys
NAMES = """HOME=house BOX=package SETTINGS=settings USER=user USERS=users CAMERA=camera IMAGE=image IMAGES=images BELL=bell
CALENDAR=calendar CLOCK=clock SEARCH=search PLUS=plus MINUS=minus CHECK=check CLOSE=x LEFT=chevron-left RIGHT=chevron-right
DOWN=chevron-down UP=chevron-up BACK=arrow-left FORWARD=arrow-right MENU=menu MORE=ellipsis-vertical TRASH=trash-2 EDIT=pencil
SAVE=save SHARE=share-2 DOWNLOAD=download UPLOAD=upload HEART=heart STAR=star PIN=map-pin MAP=map PHONE=phone MAIL=mail
CHAT=message-circle CART=shopping-cart CARD=credit-card CHART=chart-column TASKS=list-checks FILE=file-text FOLDER=folder
LOCK=lock EYE=eye EYE_OFF=eye-off INFO=info WARNING=triangle-alert HELP=circle-help LOGOUT=log-out REFRESH=refresh-cw
FILTER=funnel TAG=tag TRUCK=truck STORE=store WALLET=wallet QR=qr-code LINK=link GLOBE=globe SUN=sun MOON=moon OFFLINE=wifi-off""".split()
def attrs(t): return dict(re.findall(r'([\w-]+)="([^"]*)"', t))
def f(v): return ('%.3f' % float(v)).rstrip('0').rstrip('.')
out = []
for n in NAMES:
    name, file = n.split('=')
    svg = open(f'{sys.argv[1]}/{file}.svg').read()
    d = []
    for tag, body in re.findall(r'<(path|circle|rect|line|polyline|polygon|ellipse)\s([^>]*?)/?>', svg):
        a = attrs(body)
        if tag == 'path':
            # Una "m" inicial es absoluta, pero deja de serlo al unir los trazos.
            d.append(re.sub(r'^m\s*(-?[\d.]+)[\s,]*(-?[\d.]+)\s*(?=[-\d.])', r'M\1 \2l', a['d']) if re.match(r'^m\s*-?[\d.]+[\s,]*-?[\d.]+\s*[-\d.]', a['d']) else re.sub('^m', 'M', a['d']))
        elif tag == 'line': d.append(f"M{a['x1']} {a['y1']}L{a['x2']} {a['y2']}")
        elif tag in ('polyline', 'polygon'):
            p = re.split(r'[\s,]+', a['points'].strip()); d.append('M' + p[0] + ' ' + p[1] + ''.join(f'L{p[i]} {p[i+1]}' for i in range(2, len(p), 2)) + ('Z' if tag == 'polygon' else ''))
        elif tag == 'circle':
            x, y, r = float(a['cx']), float(a['cy']), float(a['r']); d.append(f"M{f(x-r)} {f(y)}a{f(r)} {f(r)} 0 1 0 {f(2*r)} 0a{f(r)} {f(r)} 0 1 0 {f(-2*r)} 0")
        elif tag == 'rect':
            x, y, w, h = (float(a.get(k, 0)) for k in ('x', 'y', 'width', 'height')); r = float(a.get('rx', a.get('ry', 0)))
            d.append(f"M{f(x+r)} {f(y)}h{f(w-2*r)}a{f(r)} {f(r)} 0 0 1 {f(r)} {f(r)}v{f(h-2*r)}a{f(r)} {f(r)} 0 0 1 {f(-r)} {f(r)}h{f(2*r-w)}a{f(r)} {f(r)} 0 0 1 {f(-r)} {f(-r)}v{f(2*r-h)}a{f(r)} {f(r)} 0 0 1 {f(r)} {f(-r)}z")
        else: raise SystemExit(f'{file}: {tag}')
    out.append(f'    {name}("{" ".join(d)}")')
print('''package roboj.ui;

/** Iconos de Lucide (licencia ISC, ver NOTICE). Generado por tools/icons.py. */
public enum Icon {
''' + ',\n'.join(out) + ''';

    private final String data;
    private Path path;

    Icon(String data) {
        this.data = data;
    }

    /** Trazo en una cuadrícula de 24 x 24. */
    public Path path() {
        if (path == null) path = Path.svg(data);
        return path;
    }
}''')
