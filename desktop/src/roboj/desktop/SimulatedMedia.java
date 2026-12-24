package roboj.desktop;

import java.awt.Desktop;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.function.Consumer;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.Clip;
import javax.sound.sampled.FloatControl;
import javax.sound.sampled.LineEvent;
import javax.swing.SwingUtilities;
import roboj.device.Http;
import roboj.device.NowPlaying;
import roboj.platform.Later;
import roboj.platform.Media;
import roboj.platform.Playback;
import roboj.platform.VideoBox;

/** Sound in the simulator. Java only plays WAV: the rest advances in silence, to try the screens. */
final class SimulatedMedia implements Media {
    private static final double PRETENDED = 180;

    private final Project project;
    private final Consumer<String> note;

    SimulatedMedia(Project project, Consumer<String> note) {
        this.project = project;
        this.note = note;
    }

    private Path file(String source) {
        Path inApp = project.resources().resolve(source);
        return Files.exists(inApp) ? inApp : project.dir.resolve("build/data/files").resolve(source);
    }

    private static boolean wav(String source) {
        return source.toLowerCase(Locale.ROOT).endsWith(".wav");
    }

    private Clip load(String source) throws Exception {
        byte[] data = source.startsWith("http") ? Http.send("GET", source, null) : Files.readAllBytes(file(source));
        Clip clip = AudioSystem.getClip();
        clip.open(AudioSystem.getAudioInputStream(new ByteArrayInputStream(data)));
        return clip;
    }

    @Override
    public Playback audio(String source, Playback.Listener listener) {
        return new Simulated(source, listener);
    }

    @Override
    public void sound(String source) {
        if (!source.startsWith("http") && !Files.exists(file(source))) note.accept("Sound: there is no " + source + " in res/");
        else if (!wav(source)) note.accept("Sound (simulated): " + source);
        else apart(() -> {
            Clip clip = load(source);
            clip.addLineListener(e -> { if (e.getType() == LineEvent.Type.STOP) clip.close(); });
            clip.start();
        }, e -> note.accept("Sound (simulated): " + source));
    }

    private interface Work {
        void run() throws Exception;
    }

    private static void apart(Work work, Consumer<Exception> failed) {
        Thread t = new Thread(() -> {
            try {
                work.run();
            } catch (Exception | LinkageError e) {
                SwingUtilities.invokeLater(() -> failed.accept(e instanceof Exception x ? x : new Exception(e)));
            }
        }, "roboj-sound");
        t.setDaemon(true);
        t.start();
    }

    @Override
    public VideoBox video(String source, Playback.Listener listener) {
        Playback playback = new Simulated(source, listener);
        return new VideoBox() {
            @Override public Playback playback() { return playback; }
            @Override public void place(float x, float y, float w, float h, float left, float top, float right, float bottom) {}
            @Override public void hide() {}
            @Override public boolean embedded() { return false; }

            @Override
            public void openOutside() {
                try {
                    if (source.startsWith("http")) Desktop.getDesktop().browse(URI.create(source));
                    else Desktop.getDesktop().open(new File(file(source).toString()));
                } catch (Exception e) {
                    note.accept("Could not open " + source);
                }
            }
        };
    }

    private final class Simulated implements Playback {
        private final Listener listener;
        /** Null if Java cannot play it. */
        private Clip clip;
        private boolean wanted, closed;
        private double base, length;
        private long since;
        private int turn;

        Simulated(String source, Listener listener) {
            this.listener = listener;
            if (!source.startsWith("http") && !Files.exists(file(source))) {
                listener.failed("there is no " + source + " in res/ or in Files");
            } else if (wav(source)) {
                apart(() -> {
                    Clip loaded = load(source);
                    SwingUtilities.invokeLater(() -> {
                        if (closed) {
                            loaded.close();
                            return;
                        }
                        clip = loaded;
                        length = loaded.getMicrosecondLength() / 1e6;
                        loaded.setMicrosecondPosition((long) (base * 1e6));
                        if (wanted) play();
                    });
                }, e -> pretend(source));
            } else {
                pretend(source);
            }
        }

        private void pretend(String source) {
            length = PRETENDED;
            note.accept("Simulated without sound: Java only plays WAV, not " + source.replaceAll(".*/", ""));
        }

        @Override
        public void play() {
            wanted = true;
            since = System.nanoTime();
            if (clip != null) clip.start();
            int mine = ++turn;
            if (length > 0) Later.run((long) Math.max(0, (length - base) * 1000), () -> {
                if (turn != mine || !wanted || closed) return;
                base = length;
                wanted = false;
                listener.ended();
            });
        }

        @Override
        public void pause() {
            base = position();
            wanted = false;
            turn++;
            if (clip != null) clip.stop();
        }

        @Override
        public void seek(double seconds) {
            base = seconds;
            since = System.nanoTime();
            if (clip != null) clip.setMicrosecondPosition((long) (seconds * 1e6));
            if (wanted) play();
        }

        @Override
        public double position() {
            return wanted && length > 0 ? Math.min(length, base + (System.nanoTime() - since) / 1e9) : base;
        }

        @Override
        public double duration() {
            return length;
        }

        @Override
        public void volume(double level) {
            if (clip == null || !clip.isControlSupported(FloatControl.Type.MASTER_GAIN)) return;
            FloatControl gain = (FloatControl) clip.getControl(FloatControl.Type.MASTER_GAIN);
            gain.setValue((float) Math.max(gain.getMinimum(), Math.min(gain.getMaximum(), 20 * Math.log10(Math.max(0.0001, level)))));
        }

        @Override
        public void background(NowPlaying info) {
            note.accept("Lock screen (simulated): " + info.title() + " · " + info.artist());
        }

        @Override
        public void close() {
            closed = true;
            wanted = false;
            if (clip != null) clip.close();
        }
    }
}
