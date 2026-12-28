package roboj.desktop;

import java.io.IOException;
import java.net.UnknownHostException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.function.Consumer;
import roboj.device.Http;
import roboj.testing.Responses;

/** The answers of {@code responses.http}, instead of those of the internet. What changes in the file is used at once. */
final class SimulatedServers implements Http.Sender {
    private static final String SAMPLE = """
            # What the servers answer in the simulator and in "roboj test". It does not go in the app.
            # What is not here goes to the internet. An asterisk is any text.

            GET https://api.example.com/products

            [{"name": "Coffee", "price": 250}]

            ###
            POST https://api.example.com/orders
            status: 500
            delay: 2000
            """;

    private final Path file;
    private final SimulatedNetwork network;
    private final Consumer<String> note;
    private final Responses responses = new Responses();
    private volatile boolean on = true;
    private long read = -1;

    SimulatedServers(Path project, SimulatedNetwork network, Consumer<String> note) {
        file = project.resolve(Responses.FILE);
        this.network = network;
        this.note = note;
    }

    boolean on() {
        return on;
    }

    void on(boolean yes) {
        on = yes;
    }

    /** How many there are. */
    int size() {
        refresh();
        return responses.size();
    }

    /** The file, with an example if there was none. */
    Path edit() throws IOException {
        if (!Files.exists(file)) Files.writeString(file, SAMPLE);
        return file;
    }

    @Override
    public byte[] send(String method, String url, byte[] json) throws IOException {
        if (!on) return Http.direct(method, url, json);
        refresh();
        if (network.speed() == SimulatedNetwork.Speed.OFF) throw new UnknownHostException(url);
        if (network.speed().delay > 0) pause(network.speed().delay);
        return responses.send(method, url, json);
    }

    private synchronized void refresh() {
        try {
            long now = Files.exists(file) ? Files.getLastModifiedTime(file).toMillis() : 0;
            if (now == read) return;
            read = now;
            responses.read(file);
        } catch (IOException e) {
            note.accept(e.getMessage());
        }
    }

    private static void pause(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
