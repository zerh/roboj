package roboj.ui;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.function.BooleanSupplier;
import javax.tools.ToolProvider;
import roboj.device.Audio;
import roboj.device.Background;
import roboj.device.NowPlaying;
import roboj.device.Player;
import roboj.lower.Permission;
import roboj.signal.Signal;
import roboj.testing.FakePlatform;
import roboj.testing.FakePlayback;

/** Sound, video and work that ends outside of the app. */
final class MediaTests {
    private MediaTests() {}

    private static void check(boolean ok, Object about) {
        if (!ok) throw new AssertionError(about);
    }

    private static final class Rig {
        final FakePlatform phone = new FakePlatform();
        final UI ui;
        double t;

        Rig(Component... content) {
            ui = new UI(phone, "", false);
            ui.resize(400, 800, 0, 0);
            Screen screen = new Screen() {{ add(content); style("padding: 0"); }};
            ui.start(new App() {
                @Override public Page start() { return screen; }
            });
            run(100);
        }

        void run(double millis) {
            for (double end = t + millis; t < end; t += 10) ui.frame(AllTests.BLANK, t);
        }

        /** The player asks where it is every quarter of a second, on the clock of the computer. */
        void until(BooleanSupplier condition, String what) throws InterruptedException {
            for (int i = 0; i < 300 && !condition.getAsBoolean(); i++) {
                Thread.sleep(10);
                phone.finishBackgroundWork();
            }
            check(condition.getAsBoolean(), what);
        }
    }

    static void all(MapTests.Runner on) {
        on.test("audio: its state are signals, and a slider moves it", () -> {
            Rig r = new Rig(new Text("x"));
            Player song = Audio.open("song.mp3");
            FakePlayback p = r.phone.players.get(0);
            check(song.duration().get() == 100 && !song.playing().get(), song.duration());
            song.toggle();
            check(p.playing && song.playing().get(), "it does not play");
            p.at(25);
            r.until(() -> song.progress().get() == 0.25, "the progress does not follow");
            check(song.position().get() == 25, song.position().get());
            song.progress().set(0.5);
            check(p.position == 50, p.position);
            song.seek(900);
            check(p.position == 100, p.position);
            p.outside(false);
            check(!song.playing().get(), "the lock screen paused it, and the button does not know");
            song.close();
            song.play();
            check(p.closed && !p.playing, "it plays after closing it");
        });
        on.test("audio: at the end it says so, and plays again from the beginning", () -> {
            Rig r = new Rig(new Text("x"));
            int[] ends = {0};
            Player song = Audio.open("song.mp3").onEnd(() -> ends[0]++).volume(3).background(new NowPlaying("Title", "Artist"));
            FakePlayback p = r.phone.players.get(0);
            check(p.volume == 1 && p.background.title().equals("Title"), p.volume);
            song.play();
            p.at(100);
            p.end();
            check(ends[0] == 1 && !song.playing().get() && song.progress().get() == 1, song.progress().get());
            song.play();
            check(p.position == 0 && p.playing, p.position);
            Audio.play("ding.mp3");
            check(r.phone.sounds.equals(List.of("ding.mp3")), r.phone.sounds);
            new Rig(new Text("another app"));
            check(p.closed, "what was sounding belongs to the previous app");
        });
        on.test("video: goes where its component is, and hides under a dialog", () -> {
            Video video = new Video("clip.mp4");
            ScrollView list = new ScrollView(new Column(new Column().style("height: 100"), video, new Column().style("height: 2000")).style("gap: 0"));
            Rig r = new Rig(new Column().style("height: 50"), list);
            FakePlayback p = r.phone.players.get(0);
            float top = video.windowPosition()[1];
            check(video.h == 225 && p.visible[1] == top && p.visible[3] == top + 225, video.h + " " + top);
            list.wheel(150);
            r.run(50);
            check(p.visible[1] == list.windowPosition()[1] && p.visible[3] == top + 75, "it is not cut: " + p.visible[1] + " " + p.visible[3]);
            list.wheel(500);
            r.run(50);
            check(p.visible == null, "it is still seen");
            list.wheel(-900);
            Dialog.alert("Over the video");
            r.run(500);
            check(p.visible == null, "over the dialog");
            r.ui.back();
            r.run(800);
            check(p.visible != null, "it did not come back");
            video.player().play();
            check(p.playing, "its player does not work");
        });
        on.test("video: a plugin can bring another player", () -> {
            FakePlatform other = new FakePlatform();
            roboj.plugin.Plugins.offer(roboj.platform.Videos.class, other::media);
            try {
                Rig r = new Rig(new Video("clip.mp4"));
                check(r.phone.players.isEmpty() && other.players.size() == 1, other.players);
            } finally {
                roboj.plugin.Plugins.clear();
            }
        });
        on.test("video: another screen, and a video that appears and disappears", () -> {
            Signal<Boolean> there = Signal.signal(false);
            Rig r = new Rig(new Dynamic(() -> there.get() ? new Video("a.mp4").autoplay() : new Text("no")));
            there.set(true);
            r.run(50);
            FakePlayback p = r.phone.players.get(0);
            check(p.playing && p.visible != null, "autoplay");
            r.ui.push(new Screen() {{ title("Other"); }});
            r.run(50);
            check(p.visible == null, "over the screen that enters");
            r.run(1000);
            check(p.visible == null, "over the other screen");
            r.ui.back();
            r.run(1000);
            check(p.visible != null, "back");
            there.set(false);
            r.run(50);
            check(p.closed && r.ui.natives.isEmpty(), "still open");
        });
        on.test("background: asks for time and gives it back, also after an error", () -> {
            Rig r = new Rig(new Text("x"));
            StringBuilder said = new StringBuilder();
            Background.finish(() -> 7, v -> said.append(v), e -> said.append("no"));
            check(r.phone.stillWorking == 1, r.phone.stillWorking);
            Background.finish(() -> { throw new java.io.IOException("x"); }, v -> {}, e -> said.append(e.getMessage()));
            r.phone.finishBackgroundWork();
            check(r.phone.backgroundWork == 2 && r.phone.stillWorking == 0, r.phone.stillWorking);
            check(said.length() == 2 && said.indexOf("7") >= 0 && said.indexOf("x") >= 0, said);
        });
        on.test("permissions: background sound is declared only if it is used", () -> {
            for (boolean uses : new boolean[] {true, false}) {
                Path dir = Files.createTempDirectory("roboj");
                Files.writeString(dir.resolve("A.java"), "class A { void x() { roboj.device.Audio.open(\"a.mp3\")" + (uses ? ".background(new roboj.device.NowPlaying(\"a\", \"b\"))" : "") + ".play(); } }");
                ToolProvider.getSystemJavaCompiler().run(null, null, null, "-proc:none", "-cp", System.getProperty("java.class.path"), "-d", dir.toString(), dir.resolve("A.java").toString());
                check(Permission.usedBy(new roboj.lower.AppCode(dir)).equals(uses ? Set.of(Permission.PLAYBACK) : Set.of()), Permission.usedBy(new roboj.lower.AppCode(dir)));
            }
        });
    }
}
