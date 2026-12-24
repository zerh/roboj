package shop;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import roboj.data.Database;
import roboj.data.DatabaseException;
import roboj.data.Files;
import roboj.device.Audio;
import roboj.device.NowPlaying;
import roboj.device.Player;
import roboj.platform.Later;

/** Only for CI: uses the data services on the phone itself, and prints what happened. See tools/ci-data.py. */
final class DataCheck {
    private DataCheck() {}

    record Row(int id, String name, Double unitPrice, boolean sale, LocalDate since, byte[] photo) {}

    record Total(String name, long total) {}

    static void run() {
        // Closed at once: Android used to end the app if the sound stopped before its notification was ready.
        for (boolean pause : new boolean[] {false, true}) {
            Player quick = Audio.open("clip.mp4").volume(0).background(new NowPlaying("Quick", "RoboJ"));
            quick.play();
            if (pause) quick.pause();
            quick.close();
        }
        media("audio", Audio.open("clip.mp4").volume(0.1).background(new NowPlaying("Check", "RoboJ")), true);
        Database old = Database.open("check").version(1, "CREATE TABLE item (id INTEGER PRIMARY KEY, name TEXT, unit_price REAL)");
        try {
            files();
            Database.delete("check");
            old.run("INSERT INTO item VALUES (?, ?, ?)", 1, "Café ñ 🙂", 4.5);
            Database db = Database.open("check")
                .version(1, "CREATE TABLE item (id INTEGER PRIMARY KEY, name TEXT, unit_price REAL)")
                .version(2, "ALTER TABLE item ADD COLUMN sale INTEGER NOT NULL DEFAULT 1; ALTER TABLE item ADD COLUMN since TEXT; ALTER TABLE item ADD COLUMN photo BLOB");
            eq(db.insert("INSERT INTO item VALUES (?, ?, ?, ?, ?, ?)", null, null, null, false, LocalDate.of(2026, 12, 24), new byte[] {1, 0, -1}), 2L);
            List<Row> rows = db.query(Row.class, "SELECT * FROM item ORDER BY id");
            Row a = rows.get(0), b = rows.get(1);
            eq(List.of(a.id(), a.name(), a.unitPrice(), a.sale()), List.of(1, "Café ñ 🙂", 4.5, true));
            eq(a.since() == null && a.photo() == null && b.name() == null && b.unitPrice() == null, true);
            eq(b.since() + Arrays.toString(b.photo()), "2026-12-24[1, 0, -1]");
            eq(db.query(Total.class, "SELECT coalesce(name, '-') AS name, count(*) AS total FROM item WHERE id + 0 >= ? GROUP BY name ORDER BY id", 1).size(), 2);
            var live = db.live(Integer.class, "SELECT count(*) FROM item");
            eq(live.get(), List.of(2));
            try {
                db.transaction(() -> {
                    db.run("DELETE FROM item");
                    db.run("INSERT INTO nothing VALUES (1)");
                });
                throw new AssertionError("the error was not noticed");
            } catch (DatabaseException e) {
                eq(e.getMessage().contains("nothing"), true);
            }
            eq(live.get(), List.of(2));
            eq(db.run("DELETE FROM item WHERE id = ?", 1), 1);
            eq(live.get(), List.of(1));
            eq(db.first(r -> r.getInt("id") + r.get("since", LocalDate.class).getYear(), "SELECT * FROM item"), 2028);
            String version = db.first(String.class, "SELECT sqlite_version()");
            Database.delete("check");
            System.out.println("DATA OK SQLite " + version);
        } catch (Throwable e) {
            System.out.println("DATA FAILED " + e);
            e.printStackTrace();
        }
    }

    /** Plays it for a while and tells how far it got. */
    static void media(String what, Player p, boolean close) {
        p.play();
        Later.run(5000, () -> {
            double at = p.position().get(), length = p.duration().get();
            System.out.println("MEDIA " + (length > 5 && length < 7 && at > 0.5 ? "OK " : "FAILED ") + what + " " + at + " of " + length);
            if (close) p.close();
        });
    }

    private static void files() {
        Files.delete("check");
        Files.write("check/a/uno.txt", "¡Hola!");
        Files.write("check/b", new byte[] {7});
        eq(Files.list("check"), List.of("a/", "b"));
        eq(Files.readText("check/a/uno.txt"), "¡Hola!");
        Files.delete("check");
        eq(Files.exists("check"), false);
    }

    private static void eq(Object actual, Object expected) {
        if (!Objects.equals(actual, expected)) throw new AssertionError("expected " + expected + " but got " + actual);
    }
}
