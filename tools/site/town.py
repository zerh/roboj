"""Draws the tiles of an invented town, for the guide's pictures: no real map is copied.
Usage: town.py <folder>. Needs cairocffi."""
import math, pathlib, random, sys
import cairocffi as cairo

ZOOM, TILE, PIXELS = 15, 256, 512
CENTER = (18.4700, -69.9000)
ANGLE = math.radians(-11)
ACROSS, DOWN = 5, 8


def world(lat, lon):
    side = TILE * 2 ** ZOOM
    s = math.sin(math.radians(lat))
    return (lon / 360 + .5) * side, (.5 - math.log((1 + s) / (1 - s)) / (4 * math.pi)) * side


def place(u, v):
    """Latitude and longitude of a point of the town: u along the streets, v across, in points from the center."""
    cx, cy = world(*CENTER)
    x, y = cx + u * math.cos(ANGLE) - v * math.sin(ANGLE), cy + u * math.sin(ANGLE) + v * math.cos(ANGLE)
    side = TILE * 2 ** ZOOM
    return math.degrees(math.atan(math.sinh(math.pi * (1 - 2 * y / side)))), (x / side - .5) * 360


def rgb(c, h):
    c.set_source_rgb(*(int(h[i:i + 2], 16) / 255 for i in (0, 2, 4)))


def town(c):
    rnd = random.Random(7)
    rgb(c, 'eef0ec'); c.paint()
    streets, avenues = range(-700, 701, 70), range(-840, 841, 210)
    # Blocks of houses.
    for i in streets:
        for j in range(-910, 911, 70):
            for k in range(3):
                for m in range(2):
                    if rnd.random() < .16:
                        continue
                    rgb(c, rnd.choice(['e0e2de', 'e4e2dc', 'dde1e0']))
                    c.rectangle(i + 9 + k * 18, j + 9 + m * 27, 13 + rnd.random() * 3, 20 + rnd.random() * 4); c.fill()
    for x, y, w, h in ((-140, -210, 140, 140), (210, 70, 70, 140), (-420, 140, 140, 70), (280, -420, 140, 140)):
        rgb(c, 'c9e4c0'); c.rectangle(x + 5, y + 5, w - 10, h - 10); c.fill()
        for _ in range(int(w * h / 700)):
            rgb(c, 'b2d6a6'); c.arc(x + 14 + rnd.random() * (w - 28), y + 14 + rnd.random() * (h - 28), 3 + rnd.random() * 3, 0, 7); c.fill()

    def river():
        c.move_to(-900, -640); c.curve_to(-380, -560, -330, -330, 20, -345); c.curve_to(330, -355, 420, -560, 900, -520)
    c.set_line_cap(cairo.LINE_CAP_ROUND)
    for edge in (True, False):
        for i in streets:
            wide = 13 if i % 210 == 0 else 7
            rgb(c, ('d3b98a' if wide > 9 else 'd5d8d4') if edge else ('fbe3ae' if wide > 9 else 'ffffff'))
            c.set_line_width(wide + (1.6 if edge else 0))
            c.move_to(i, -910); c.line_to(i, 910); c.stroke()
        for j in range(-910, 911, 70):
            wide = 13 if j in avenues else 7
            rgb(c, ('d3b98a' if wide > 9 else 'd5d8d4') if edge else ('fbe3ae' if wide > 9 else 'ffffff'))
            c.set_line_width(wide + (1.6 if edge else 0))
            c.move_to(-910, j); c.line_to(910, j); c.stroke()
    c.set_line_width(34); rgb(c, 'a9d3ec'); river(); c.stroke()
    for i in (-420, -210, 0, 210, 420):  # Bridges.
        c.save(); c.rectangle(i - 7, -700, 14, 420); c.clip()
        rgb(c, 'fbe3ae'); c.set_line_width(12); c.move_to(i, -700); c.line_to(i, -280); c.stroke(); c.restore()
    # The sea.
    c.move_to(-1200, 420); c.curve_to(-700, 330, -420, 440, -120, 395); c.curve_to(150, 350, 420, 470, 1200, 360)
    c.line_to(1200, 1400); c.line_to(-1200, 1400); c.close_path()
    rgb(c, 'f3e6c0'); c.set_line_width(26); c.stroke_preserve(); rgb(c, 'a9d3ec'); c.fill()
    c.select_font_face('Inter', cairo.FONT_SLANT_NORMAL, cairo.FONT_WEIGHT_BOLD)
    for text, u, v, size, color in (('Central Park', -112, -136, 11, '4b7f3f'), ('Bay of RoboJ', -70, 500, 15, '4d87a8'), ('OLD TOWN', 60, -30, 12, '6b7280'), ('RIVERSIDE', -190, -262, 12, '6b7280')):
        c.set_font_size(size); c.move_to(u, v); c.text_path(text)
        c.set_source_rgba(1, 1, 1, .85); c.set_line_width(3.5); c.stroke_preserve(); rgb(c, color); c.fill()


if __name__ == '__main__':
    out = pathlib.Path(sys.argv[1])
    cx, cy = world(*CENTER)
    first_x, first_y = int(cx // TILE) - ACROSS // 2, int(cy // TILE) - DOWN // 2
    s = cairo.ImageSurface(cairo.FORMAT_RGB24, ACROSS * PIXELS, DOWN * PIXELS)
    c = cairo.Context(s)
    c.scale(PIXELS / TILE, PIXELS / TILE)
    c.translate(cx - first_x * TILE, cy - first_y * TILE)
    c.rotate(ANGLE)
    town(c)
    for i in range(ACROSS):
        for j in range(DOWN):
            t = cairo.ImageSurface(cairo.FORMAT_RGB24, PIXELS, PIXELS)
            d = cairo.Context(t)
            d.set_source_surface(s, -i * PIXELS, -j * PIXELS); d.paint()
            f = out / str(ZOOM) / str(first_x + i) / f'{first_y + j}.png'
            f.parent.mkdir(parents=True, exist_ok=True)
            t.write_to_png(str(f))
