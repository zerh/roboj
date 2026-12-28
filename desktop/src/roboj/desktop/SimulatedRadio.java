package roboj.desktop;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import roboj.bluetooth.FakeDevice;
import roboj.bluetooth.FakeRadio;
import roboj.bluetooth.Problem;

/** The devices of {@code bluetooth.txt}. Without the file, there is a band that counts the beats of the heart. */
public final class SimulatedRadio extends FakeRadio {
    static final String FILE = "bluetooth.txt";
    static final String SAMPLE = """
            # Devices that are near the phone in the simulator. This file does not go in the app.
            # First the name, and then a line for each value: its service, its name and what it has, in hexadecimal.
            # With "every" and milliseconds, it goes through several.

            Heart band
            180d 2a37 every 1000: 00 48, 00 4b, 00 4e, 00 4a
            180d 2a38: 01
            180f 2a19: 5a

            ###
            Lamp
            fff0 fff1: 00
            """;
    private static final String VALUE = "(\\S+)\\s+(\\S+?)(?:\\s+every\\s+(\\d+))?\\s*:(.*)";

    /** The radio of the app that is open, to change it from the settings. */
    private static SimulatedRadio current;
    private static Path project = Path.of(".");
    private static Problem chosen;

    private final List<Timer> timers = new ArrayList<>();

    public SimulatedRadio() {
        if (current != null) current.timers.forEach(Timer::stop);
        current = this;
        problem = chosen;
        try {
            Path file = project.resolve(FILE);
            read(Files.exists(file) ? Files.readString(file) : SAMPLE);
        } catch (IOException | IllegalArgumentException e) {
            System.err.println(e.getMessage());
        }
    }

    static void in(Path folder) {
        project = folder;
    }

    /** What a person does in the settings of the phone. Turning it off also ends the connections. */
    static void turn(Problem next) {
        chosen = next;
        if (current == null) return;
        current.problem = next;
        if (next != null) lose();
    }

    /** As if all the devices went far. */
    static void lose() {
        if (current != null) current.devices().forEach(FakeDevice::leave);
    }

    /** Of the file, with an example if there was none. */
    static Path edit() throws IOException {
        Path file = project.resolve(FILE);
        if (!Files.exists(file)) Files.writeString(file, SAMPLE, StandardCharsets.UTF_8);
        return file;
    }

    /** They appear one after another, as in a room. */
    @Override
    public Runnable scan(java.util.UUID service, Sight sight) {
        boolean[] stopped = {false};
        List<Runnable> stops = new ArrayList<>();
        Timer wait = new Timer(700, e -> {
            if (!stopped[0]) stops.add(super.scan(service, sight));
        });
        wait.setRepeats(false);
        wait.start();
        return () -> {
            stopped[0] = true;
            stops.forEach(Runnable::run);
        };
    }

    @Override
    public void prepare(Consumer<Problem> done) {
        SwingUtilities.invokeLater(() -> done.accept(problem));
    }

    private void read(String text) {
        FakeDevice device = null;
        int number = 0;
        for (String raw : text.split("\\R")) {
            number++;
            String line = raw.strip();
            if (line.startsWith("###")) device = null;
            if (line.isEmpty() || line.startsWith("#")) continue;
            if (device == null) {
                add(device = new FakeDevice(line));
                continue;
            }
            var m = java.util.regex.Pattern.compile(VALUE).matcher(line);
            if (!m.matches()) throw new IllegalArgumentException(FILE + ":" + number + "  expected a service, a value and what it has, such as 180d 2a37: 00 48");
            value(device, m.group(1), m.group(2), m.group(3) == null ? 0 : Integer.parseInt(m.group(3)), m.group(4));
        }
    }

    private void value(FakeDevice device, String service, String name, int every, String written) {
        List<byte[]> all = new ArrayList<>();
        for (String one : written.split(",")) all.add(bytes(one));
        device.with(service, name, all.get(0));
        if (every == 0) return;
        int[] at = {0};
        Timer t = new Timer(every, e -> device.says(service, name, all.get(++at[0] % all.size())));
        timers.add(t);
        t.start();
    }

    private static byte[] bytes(String text) {
        String hex = text.replaceAll("\\s+", "");
        if (!hex.matches("([0-9a-fA-F]{2})*")) throw new IllegalArgumentException(FILE + ": \"" + text.strip() + "\" is not hexadecimal, such as 00 48");
        return java.util.HexFormat.of().parseHex(hex);
    }
}
