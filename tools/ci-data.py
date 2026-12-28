"""Makes the example check files, databases, maps and a library when it opens on a phone. Usage: python3 tools/ci-data.py <project>"""
import math, pathlib, shutil, sqlite3, struct, subprocess, sys, zlib

project = pathlib.Path(sys.argv[1])
src = project / 'src/shop'
for name in ('DataCheck.java', 'JsonCheck.java'):
    shutil.copy(pathlib.Path(__file__).parent / 'ci' / name, src)
subprocess.run([pathlib.Path(__file__).parent.parent / 'roboj', 'add', 'com.google.code.gson:gson', 'webview', 'biometrics', 'camera', project], check=True)


def change(path, old, new):
    text = path.read_text()
    assert text.count(old) == 1, old
    path.write_text(text.replace(old, new))


change(src / 'Shop.java', 'return new MainLayout();', 'JsonCheck.run();\n        DataCheck.run();\n        return new MainLayout();')

# A plugin as "roboj create plugin" makes it.
roboj = pathlib.Path(__file__).parent.parent / 'roboj'
plugin = project / 'build/hand-made'
shutil.rmtree(plugin, ignore_errors=True)
plugin.parent.mkdir(exist_ok=True)
subprocess.run([roboj, 'create', 'plugin', plugin], check=True)
subprocess.run([roboj, 'test', plugin], check=True)
subprocess.run([roboj, 'pack', plugin], check=True)
subprocess.run([roboj, 'add', plugin / 'build/hand-made.jar', project], check=True)

# When the person leaves the app and comes back.
change(src / 'Shop.java', '            title("My shop");\n', '            title("My shop");\n            bind(roboj.ui.AppState.now(), state -> System.out.println("STATE " + state));\n')


def png(r, g, b):
    """A tile with a border, to notice the ones that are out of place."""
    dark = bytes((r // 2, g // 2, b // 2))
    rows = b''.join(b'\0' + (dark * 256 if y < 2 else dark * 2 + bytes((r, g, b)) * 254) for y in range(256))
    chunk = lambda kind, data: struct.pack('>I', len(data)) + kind + data + struct.pack('>I', zlib.crc32(kind + data))
    return b'\x89PNG\r\n\x1a\n' + chunk(b'IHDR', struct.pack('>IIBBBBB', 256, 256, 8, 2, 0, 0, 0)) + chunk(b'IDAT', zlib.compress(rows)) + chunk(b'IEND', b'')


shutil.copy(pathlib.Path(__file__).parent / 'ci/clip.mp4', project / 'res')
(project / 'res/check.html').write_text('<!DOCTYPE html><title>Check</title><meta name="viewport" content="width=device-width"><body style="background:#def"><h2>A page of the app</h2><script>roboj.send("PAGE OK")</script>')
change(src / 'SettingsScreen.java', '        title("Settings");\n', '''        title("Settings");
        Video video = new Video("clip.mp4");
        add(video.style("height: 200"));
        roboj.web.WebView web = new roboj.web.WebView("check.html").onMessage(m -> System.out.println("WEB " + m));
        add(web.style("height: 120"));
        bind(web.title, t -> { if (!t.isEmpty()) System.out.println("WEB title " + t + " at " + web.address.get()); });
        bind(web.error, e -> { if (!e.isEmpty()) System.out.println("WEB error " + e); });
        web.run("roboj.send('waited')");
        roboj.platform.Later.run(4000, () -> web.run("roboj.send('RUN OK ' + document.title)"));
        roboj.camera.CameraView camera = new roboj.camera.CameraView().onCode(c -> System.out.println("CAMERA code " + c));
        add(camera.style("height: 160"));
        bind(camera.error, e -> { if (!e.isEmpty()) System.out.println("CAMERA error " + e); });
        bind(camera.ready, yes -> { if (yes) camera.takePhoto(p -> System.out.println("CAMERA OK photo of " + p.size())); });
        System.out.println("PLUGIN mine on " + handmade.HandMade.now().model());
        System.out.println("PLUGIN biometrics " + roboj.biometrics.Biometrics.available());
        roboj.platform.Later.run(500, new Runnable() {
            /** It waits for the screen to be open. */
            @Override public void run() {
                try { DataCheck.media("video", video.player(), false); }
                catch (IllegalStateException e) { roboj.platform.Later.run(500, this); }
            }
        });
''')


# A map in one file, around Santo Domingo, with y from the south as the format says.
file = project / 'res/check.mbtiles'
file.unlink(missing_ok=True)
db = sqlite3.connect(file)
db.executescript('CREATE TABLE metadata (name TEXT, value TEXT); CREATE TABLE tiles (zoom_level INTEGER, tile_column INTEGER, tile_row INTEGER, tile_data BLOB)')
db.execute("INSERT INTO metadata VALUES ('format', 'png')")
for z in (13, 14):
    n, s = 2 ** z, math.sin(math.radians(18.4861))
    cx, cy = int((-69.9312 / 360 + .5) * n), int((.5 - math.log((1 + s) / (1 - s)) / (4 * math.pi)) * n)
    for x in range(cx - 4, cx + 5):
        for y in range(cy - 4, cy + 5):
            db.execute('INSERT INTO tiles VALUES (?, ?, ?, ?)', (z, x, n - 1 - y, png(200 + x * 13 % 50, 215 + y * 7 % 40, 190 + (x + y) * 11 % 60)))
db.commit()
db.close()
change(src / 'OrdersScreen.java', '        add(new Column(\n', '''        roboj.device.Position center = new roboj.device.Position(18.4861, -69.9312), away = new roboj.device.Position(18.4990, -69.9100);
        MapView map = new MapView(center, 13).add(new roboj.map.Tiles(new roboj.map.MbTiles("check.mbtiles"), "CI map").zooms(13, 14))
            .add(roboj.map.Shape.circle(center, 900)).add(roboj.map.Shape.line(java.util.List.of(center, away)).stroke("red", 5))
            .marker(center, new IconView(Icon.PIN).style("color: #006af5; width: 40; height: 40")).style("height: 220");
        map.onMove(() -> System.out.println("MAP zoom " + map.zoom()));
        add(map, new Column(
''')
