"""Compiles every piece of Java in the guide, so no example lies. Usage: java tools/Build.java && python3 tools/site/check.py"""
import os, pathlib, re, shutil, subprocess, sys
import pieces

HERE = pathlib.Path(__file__).parent
ROOT = HERE.parent.parent
WORK = ROOT / 'build/guide'
IMPORTS = '''import static roboj.signal.Signal.*;
import com.google.gson.Gson;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.text.NumberFormat;
import java.time.*;
import java.time.format.*;
import java.util.*;
import java.util.function.*;
import roboj.data.*;
import roboj.device.*;
import roboj.map.*;
import roboj.plugin.*;
import roboj.signal.*;
import roboj.testing.*;
import roboj.ui.*;
import roboj.web.WebView;
import roboj.ui.Stack;
'''
# What the short examples take for granted.
CONTEXT = '''
record Item(long id, String name) { String encode() { return name; } static Item decode(String s) { return new Item(0, s); } }
record Label(String text, int price) {}
record User(String name, int points) {}
record Product(int id, String name, int price, int stock) {}
abstract class Context extends Screen {
    static class EditScreen extends Screen { EditScreen(Product p) {} }
    static class Counter extends Composite { Counter(String n, Signal<Integer> c) {} }
    ListSignal<Product> products = listSignal();
    ListSignal<String> cart = listSignal(), messages = listSignal();
    Signal<Integer> tab = signal(0), coffees = signal(0);
    Signal<String> name = signal(""), email = signal(""), password = signal(""), result = signal("");
    Signal<Boolean> offline = signal(false), open = signal(false), error = signal(false), inStock = signal(false), onSale = signal(false);
    Signal<Photo> photo = signal(null), picture = signal(null);
    Signal<User> user = signal(null);
    Product p;
    static final Database db = Shops.db;
    Computed<List<Product>> found;
    Signal<Integer> volume = signal(0), from = signal(0), to = signal(0); void search() {}
    byte[] data; void archive(String m) {} void cancelOrder() {}
    void like() {} void load() {} void save() {} void pause() {} MapView map;
    String bigFile, text, address;
    void rename(Product p, String n) {} void sort(String o) {} void showMap(double a, double b) {}
    List<Product> parse(String s) { return List.of(); } String summarize(String s) { return s; }
}
class Shops { static final Database db = Database.open("shop"); }
class Store { static int lowStock() { return 0; } }
class ProductsScreen extends Screen {} class OrdersScreen extends Screen {} class SettingsScreen extends Screen {}
class Groceries extends Screen {}
class Shop extends App { public Page start() { return new Groceries(); } }
class Main extends App { public Page start() { return new Groceries(); } }
'''


def words(text):
    return re.sub(r'\{([^{}|\n]*)\|([^{}|\n]*)\}', r'\1', text)


shutil.rmtree(WORK, ignore_errors=True)
count = 0
blocks = []
for name in ('guide', 'components'):
    text = words((HERE / f'{name}.en.md').read_text())
    blocks += [(f'{name}{text[:m.start()].count(chr(10)) + 2}', m.group(1)) for m in re.finditer(r'^```java\n(.*?)^```$', text, re.S | re.M)]
for line, code in blocks:
    count += 1
    if re.search(r'^(public |final |abstract )*(class|sealed interface) ', code, re.M):
        body = code
    elif re.search(r'^(private|static|public|record|void) ', code, re.M):
        body = f'class Piece extends Context {{\n{code.replace("public CounterScreen()", "Piece()")}\n}}'
    else:
        body = f'class Piece extends Context {{ void run() {{\n{code}\n}} }}'
    d = WORK / f'src/{line}'
    d.mkdir(parents=True)
    context = CONTEXT
    own = ''.join(re.findall(r'^import .*\n', body, re.M))
    body = re.sub(r'^import .*\n', '', body, flags=re.M)
    inside = 'class Piece ' in body
    for name in () if inside else re.findall(r'^\S*\s*(?:class|record) (\w+)|^(?:class|record) (\w+)', body, re.M):
        name = ''.join(name)
        context = re.sub(rf'^(class|record) {name}\b.*$', '', context, flags=re.M)
        context = re.sub(rf' class {name} extends Screen {{}}', '', context)
    (d / 'All.java').write_text(f'package {line};\n{IMPORTS}{own}{context}{re.sub(r"^public ", "", body, flags=re.M)}')
# The guide shows Gson, and these are the shapes that it uses.
(WORK / 'src/com/google/gson').mkdir(parents=True)
(WORK / 'src/com/google/gson/Gson.java').write_text('package com.google.gson; public class Gson { public <T> T fromJson(String s, Class<T> t) { return null; } public String toJson(Object o) { return null; } }')
# The complete screens of the guide and of the examples page.
for f in sorted((HERE / 'samples').glob('*/*.java')):
    count += 1
    d = WORK / f'src/sample_{f.parent.name}'
    d.mkdir(parents=True)
    extra = 'class Orders extends Screen {} class Settings extends Screen {}' if f.parent.name == 'layout' else ''
    (d / f.name).write_text(f'package sample_{f.parent.name};\n{IMPORTS}{words(f.read_text())}{extra}')
for name, java, _ in pieces.pieces():
    count += 1
    d = WORK / f'src/piece_{name}'
    d.mkdir(parents=True)
    (d / 'Piece.java').write_text(f'package piece_{name};\n{IMPORTS}{words(pieces.screen(java))}')
(WORK / 'roboj.properties').write_text('name=Guide\nid=app.guide\nmain=Start\n')
java = pathlib.Path(os.environ['JAVA_HOME']) / 'bin/java' if 'JAVA_HOME' in os.environ else 'java'
print(f'{count} examples')
subprocess.run([java, '-jar', ROOT / 'roboj.jar', 'add', 'webview', 'biometrics', 'camera', WORK], check=True, stdout=subprocess.DEVNULL)
sys.exit(subprocess.run([java, '-jar', ROOT / 'roboj.jar', 'check', WORK]).returncode)
