package roboj.data;

import static roboj.signal.Signal.signal;

import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import roboj.lower.Lowering;
import roboj.platform.Disk;
import roboj.platform.FolderDisk;
import roboj.signal.Effect;
import roboj.testing.AppTester;
import roboj.testing.FakePlatform;
import roboj.ui.App;
import roboj.ui.Page;
import roboj.ui.Screen;

/** Outside the class, so that it can be loaded alone. */
record Converted(String name, int id) {}

/** Tests of {@code roboj.data}, against a real SQLite. */
public final class DataTests {
    private DataTests() {}

    public interface Check {
        void run() throws Exception;
    }

    public interface Runner {
        void test(String name, Check check);
    }

    enum Kind { DRINK, FOOD }

    record Item(int id, String name, Double unitPrice, boolean onSale, LocalDate since, Kind kind) {}

    record Named(String name) {}

    record Strict(int price) {}

    private static final String ITEMS = "CREATE TABLE item (id INTEGER PRIMARY KEY, name TEXT, unit_price REAL, on_sale INTEGER, since TEXT, kind TEXT)";

    private static void eq(Object actual, Object expected) {
        if (!Objects.equals(actual, expected)) throw new AssertionError("expected " + expected + " but got " + actual);
    }

    private static String error(Runnable r) {
        try {
            r.run();
        } catch (RuntimeException e) {
            return e.getMessage();
        }
        throw new AssertionError("it did not fail");
    }

    /** A phone that was just turned on. */
    private static FakePlatform phone() {
        FakePlatform p = new FakePlatform();
        new AppTester(new App() {
            @Override
            public Page start() {
                return new Screen() {};
            }
        }, p);
        return p;
    }

    public static void all(Runner on) {
        on.test("files: folders, text, listing and deleting", () -> {
            FakePlatform p = phone();
            Files.write("notes/a.txt", "¡Hola!");
            Files.write("notes/old/b.txt", new byte[] {1, 2});
            Files.write("c.txt", "");
            eq(Files.readText("notes/a.txt"), "¡Hola!");
            eq(Files.read("notes/none"), null);
            eq(Files.list(), List.of("c.txt", "notes/"));
            eq(Files.list("notes"), List.of("a.txt", "old/"));
            eq(Files.exists("notes/"), true);
            Files.delete("notes");
            eq(Files.exists("notes/old/b.txt"), false);
            eq(p.stored.keySet().toString(), "[files/c.txt]");
            for (String bad : List.of("../x", "/x", "a//b", "", "a/./b", "a:b")) error(() -> Files.write(bad, ""));
        });
        on.test("files on a real folder behave the same", () -> {
            Path root = java.nio.file.Files.createTempDirectory("roboj");
            Disk d = new FolderDisk(root.toFile());
            d.write("files/a/b.txt", new byte[] {1});
            d.write("files/a/b.txt", new byte[] {2, 3});
            d.write("files/c", new byte[0]);
            eq(Arrays.toString(d.read("files/a/b.txt")), "[2, 3]");
            eq(d.read("files/a"), null);
            eq(d.list("files"), List.of("a/", "c"));
            eq(d.list("files/a"), List.of("b.txt"));
            eq(d.list("nothing"), List.of());
            d.delete("files/a");
            eq(d.exists("files/a"), false);
            d.delete("files/a");
        });
        on.test("database: every type goes and comes back", () -> {
            phone();
            Database db = Database.open("types").version(1, ITEMS);
            Item a = new Item(1, "Coffee", 4.5, true, LocalDate.of(2026, 12, 24), Kind.DRINK), b = new Item(2, null, null, false, null, null);
            for (Item i : List.of(a, b)) eq(db.insert("INSERT INTO item VALUES (?, ?, ?, ?, ?, ?)", i.id(), i.name(), i.unitPrice(), i.onSale(), i.since(), i.kind()), (long) i.id());
            eq(db.query(Item.class, "SELECT * FROM item ORDER BY id"), List.of(a, b));
            eq(db.first(Integer.class, "SELECT count(*) FROM item WHERE id < ?", 2), 1);
            eq(db.first(Kind.class, "SELECT kind FROM item"), Kind.DRINK);
            eq(db.first(Item.class, "SELECT * FROM item WHERE id = 9"), null);
            eq(db.query(String.class, "SELECT name AS shown FROM item ORDER BY id"), Arrays.asList("Coffee", null));
            eq(db.first(Named.class, "SELECT upper(name) AS name FROM item WHERE id = 1"), new Named("COFFEE"));
            eq(Arrays.toString(db.first(byte[].class, "SELECT ?", new byte[] {1, 0, 2})), "[1, 0, 2]");
            eq(db.run("UPDATE item SET on_sale = ?", true), 2);
        });
        on.test("rows are also mapped by hand", () -> {
            phone();
            Database db = Database.open("rows").version(1, ITEMS, "INSERT INTO item VALUES (1, 'Coffee', 4.5, 1, '2026-12-24', NULL), (2, NULL, NULL, 0, NULL, 'FOOD')");
            RowMapper<String> all = r -> r.getInt("id") + r.getString("name") + r.get("unitPrice", Double.class) + r.getBoolean("on_sale") + r.get("since", LocalDate.class) + r.get("kind", Kind.class);
            eq(db.query(all, "SELECT * FROM item ORDER BY id"), List.of("1Coffee4.5true2026-12-24null", "2nullnullfalsenullFOOD"));
            eq(db.first(r -> r.columns(), "SELECT id, name FROM item"), List.of("id", "name"));
            eq(db.first(r -> r.getLong("n") + r.getDouble("n"), "SELECT count(*) AS n FROM item WHERE id = ?", 1), 2.0);
            eq(db.live(r -> r.getString("name"), "SELECT name FROM item WHERE id = 1").get(), List.of("Coffee"));
            eq(error(() -> db.query(r -> r.getString("nme"), "SELECT name FROM item")), "The query has no column \"nme\". It returns: name");
            // A record that does not fit is noticed even without rows.
            eq(error(() -> db.query(Named.class, "SELECT id FROM item WHERE id = 9")).startsWith("The query has no column for \"name\""), true);
        });
        on.test("database errors say what, where and how to fix it", () -> {
            phone();
            Database db = Database.open("errors").version(1, "CREATE TABLE t (name TEXT, price INTEGER); INSERT INTO t VALUES ('a', NULL)");
            String bad = error(() -> db.query(Named.class, "SELEC name FROM t"));
            eq(bad.contains("syntax error") && bad.contains("in: SELEC name FROM t") && bad.contains("SQLite 3."), true);
            eq(error(() -> db.query(Named.class, "SELECT price FROM t")), "The query has no column for \"name\" of Named. It returns: price");
            eq(error(() -> db.query(Strict.class, "SELECT price FROM t")), "The column price is empty (NULL) in some row, and int cannot be. Use Integer");
            eq(error(() -> db.query(Integer.class, "SELECT name FROM t")), "The column name has \"a\", which is not a valid Integer");
            eq(error(() -> db.query(Object.class, "SELECT name FROM t")).startsWith("Object is not a record"), true);
            eq(error(() -> db.run("UPDATE t SET name = ?, price = ?", 1)).startsWith("The SQL has 2 ? and got 1 value"), true);
            eq(error(() -> db.run("DELETE FROM t; DELETE FROM t")).startsWith("Write one statement at a time, not 2"), true);
            eq(error(() -> db.run("UPDATE t SET name = ?", new Named("x"))).startsWith("A Named cannot be saved"), true);
            eq(db.query(String.class, "SELECT name FROM t"), List.of("a"));
        });
        on.test("database versions: each phone runs what it is missing", () -> {
            phone();
            String one = "CREATE TABLE a (x INTEGER); INSERT INTO a VALUES (1)", two = "ALTER TABLE a ADD COLUMN y INTEGER DEFAULT 7";
            eq(Database.open("v").version(1, one).first(Integer.class, "SELECT x FROM a"), 1);
            // The app is updated: the same file, with one more version.
            Database updated = Database.open("v").version(1, one).version(2, two);
            eq(updated.query(Integer.class, "SELECT y FROM a"), List.of(7));
            eq(updated.first(Integer.class, "PRAGMA user_version"), 2);
            eq(error(() -> Database.open("v").version(1, one).query(Integer.class, "SELECT x FROM a")).contains("only knows up to 1"), true);
            // One that fails leaves everything as it was.
            Database broken = Database.open("v").version(1, one).version(2, two).version(3, "INSERT INTO a VALUES (5, 5)", "INSERT INTO nothing VALUES (1)");
            eq(error(() -> broken.query(Integer.class, "SELECT x FROM a")).startsWith("Version 3 of the database \"v\" failed. "), true);
            eq(updated.first(Integer.class, "SELECT count(*) FROM a"), 1);
            eq(error(() -> Database.open("v").version(2, two)), "\"v\": version 2 is out of order. The first one is 1");
            error(() -> updated.version(3, two));
        });
        on.test("database: transactions, relations and deleting it", () -> {
            phone();
            Database db = Database.open("t").version(1, "CREATE TABLE a (id INTEGER PRIMARY KEY)", "CREATE TABLE b (a INTEGER REFERENCES a(id) ON DELETE CASCADE)");
            error(() -> db.transaction(() -> {
                db.run("INSERT INTO a VALUES (1)");
                throw new IllegalStateException("changed my mind");
            }));
            eq(db.first(Integer.class, "SELECT count(*) FROM a"), 0);
            db.transaction(() -> {
                db.run("INSERT INTO a VALUES (1)");
                db.transaction(() -> db.run("INSERT INTO b VALUES (1)"));
            });
            eq(error(() -> db.run("INSERT INTO b VALUES (9)")).contains("FOREIGN KEY"), true);
            db.run("DELETE FROM a");
            eq(db.first(Integer.class, "SELECT count(*) FROM b"), 0);
            db.run("INSERT INTO a VALUES (3)");
            Database.delete("t");
            Database.delete("t");
            eq(db.query(Integer.class, "SELECT id FROM a"), List.of());
        });
        on.test("live queries repeat themselves, once per transaction", () -> {
            phone();
            Database db = Database.open("live").version(1, "CREATE TABLE a (x INTEGER)");
            var limit = signal(10);
            var small = db.live(Integer.class, "SELECT x FROM a WHERE x < ? ORDER BY x", limit);
            List<List<Integer>> seen = new ArrayList<>();
            Effect e = Effect.of(() -> seen.add(small.get()));
            db.transaction(() -> {
                db.run("INSERT INTO a VALUES (?)", 1);
                db.run("INSERT INTO a VALUES (?)", 50);
            });
            limit.set(100);
            error(() -> db.transaction(() -> {
                db.run("DELETE FROM a");
                throw new IllegalStateException();
            }));
            eq(seen, List.of(List.of(), List.of(1), List.of(1, 50)));
            e.dispose();
        });
        on.test("database from another thread: the interface hears about it in its own", () -> {
            FakePlatform p = phone();
            Database db = Database.open("threads").version(1, "CREATE TABLE a (x INTEGER)");
            var all = db.live(Integer.class, "SELECT x FROM a");
            Thread[] where = new Thread[1];
            Effect e = Effect.of(() -> {
                all.get();
                where[0] = Thread.currentThread();
            });
            where[0] = null;
            List<Thread> threads = new ArrayList<>();
            for (int i = 0; i < 4; i++) threads.add(new Thread(() -> { for (int n = 0; n < 50; n++) db.run("INSERT INTO a VALUES (1)"); }));
            for (Thread t : threads) t.start();
            for (Thread t : threads) t.join();
            eq(where[0], null);
            p.finishBackgroundWork();
            eq(where[0], Thread.currentThread());
            eq(all.get().size(), 200);
            e.dispose();
        });
        on.test("each phone has its own databases", () -> {
            phone();
            Database db = Database.open("mine").version(1, "CREATE TABLE a (x INTEGER)");
            var all = db.live(Integer.class, "SELECT x FROM a");
            db.run("INSERT INTO a VALUES (1)");
            eq(all.get(), List.of(1));
            phone();
            eq(all.get(), List.of());
        });
        on.test("SQL is split without breaking texts, comments or triggers", () -> {
            eq(sql("SELECT ';' , \"a;b\" ; -- one; two\n SELECT 'it''s; ok' /* ; */"), List.of("SELECT ';' , \"a;b\"", "SELECT 'it''s; ok'"));
            String trigger = "CREATE TRIGGER t AFTER INSERT ON a BEGIN UPDATE a SET x = CASE WHEN 1 THEN 2 END; DELETE FROM b; END";
            eq(sql(trigger + "; SELECT 1;"), List.of(trigger, "SELECT 1"));
            eq(sql("BEGIN; COMMIT;"), List.of("BEGIN", "COMMIT"));
            eq(Statement.one("SELECT ?, '?', ? -- ?").parameters(), 2);
            eq(Statement.one("SELECT ?1, ?1").parameters(), -1);
            eq(sql(" ; -- nothing"), List.of());
        });
        on.test("records converted for phones are still read", () -> {
            phone();
            String name = Converted.class.getName();
            ClassLoader here = DataTests.class.getClassLoader();
            Class<?> converted = new ClassLoader(here) {
                Class<?> define() throws Exception {
                    try (var in = here.getResourceAsStream(name.replace('.', '/') + ".class")) {
                        byte[] code = new Lowering(here).lower(in.readAllBytes());
                        return defineClass(name, code, 0, code.length);
                    }
                }
            }.define();
            eq(converted.isRecord(), false);
            eq(Database.open("x").first(converted, "SELECT 2 AS id, 'Ana' AS name").toString(), "Converted[name=Ana, id=2]");
        });
    }

    private static List<String> sql(String text) {
        return Statement.all(text).stream().map(Statement::sql).toList();
    }
}
