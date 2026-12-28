package roboj.testing;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.regex.Pattern;
import roboj.device.Http;

/**
 * What the servers answer without asking them, to program without internet and to try what goes wrong. In the simulator
 * and in the tests they come from {@code responses.http}, beside {@code roboj.properties}, which does not go in the app:
 *
 * <pre>
 * GET https://api.example.com/products
 *
 * [{"name": "Coffee", "price": 250}]
 *
 * ###
 * POST https://api.example.com/orders
 * status: 500
 * delay: 2000
 * </pre>
 *
 * An asterisk is any text. What is in none of them goes to the internet. A test can add its own:
 *
 * <pre>app.phone.responses.on("GET", "https://api.example.com/products", "[]");</pre>
 */
public final class Responses implements Http.Sender {
    public static final String FILE = "responses.http";
    private static final int REFUSED = 400;

    /** {@code file} is where the body is, or null if it is written here. */
    private record Response(String method, String url, Pattern shape, int status, int delay, byte[] body, String file) {
        Response(String method, String url, int status, int delay, byte[] body, String file) {
            this(method.toUpperCase(Locale.ROOT), url, Pattern.compile(Pattern.quote(url).replace("*", "\\E.*\\Q")), status, delay, body, file);
        }

        boolean is(String otherMethod, String otherUrl) {
            return method.equalsIgnoreCase(otherMethod) && shape.matcher(otherUrl).matches();
        }
    }

    /** What the app asked for, answered here or not: {@code GET https://api.example.com/products}. */
    public final List<String> asked = new CopyOnWriteArrayList<>();
    private final List<Response> all = new CopyOnWriteArrayList<>();
    private volatile List<Response> written = List.of();
    private volatile Path folder;

    /** The newest one of those that fit is the one that answers. */
    public Responses on(String method, String url, String body) {
        return on(method, url, 200, body);
    }

    public Responses on(String method, String url, int status, String body) {
        all.add(0, new Response(method, url, status, 0, body.getBytes(StandardCharsets.UTF_8), null));
        return this;
    }

    /** Instead of those that had been read before. Without the file, none. */
    public void read(Path file) throws IOException {
        folder = file.toAbsolutePath().getParent();
        written = Files.exists(file) ? parse(Files.readString(file)) : List.of();
    }

    public int size() {
        return all.size() + written.size();
    }

    @Override
    public byte[] send(String method, String url, byte[] json) throws IOException {
        asked.add(method + " " + url);
        for (List<Response> from : List.of(all, written)) for (Response r : from) if (r.is(method, url)) return answer(r);
        return Http.direct(method, url, json);
    }

    private byte[] answer(Response r) throws IOException {
        try {
            Thread.sleep(r.delay);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        if (r.status >= REFUSED) throw Http.refused(r.status);
        return r.file == null ? r.body : Files.readAllBytes(folder.resolve(r.file));
    }

    static List<Response> parse(String text) throws IOException {
        List<Response> out = new ArrayList<>();
        String[] lines = text.split("\\R", -1);
        for (int at = 0; at < lines.length; ) {
            if (lines[at].isBlank() || lines[at].startsWith("#")) {
                at++;
                continue;
            }
            int end = at;
            while (end < lines.length && !lines[end].startsWith("###")) end++;
            out.add(parse(lines, at, end));
            at = end;
        }
        return List.copyOf(out);
    }

    private static Response parse(String[] lines, int from, int to) throws IOException {
        String[] first = lines[from].strip().split("\\s+");
        if (first.length != 2 || !first[0].matches("[A-Za-z]+") || !first[1].contains("://")) throw wrong(from, "expected a method and an address, such as GET https://example.com");
        int status = 200, delay = 0, at = from + 1;
        String file = null;
        for (; at < to && !lines[at].isBlank(); at++) {
            String[] p = lines[at].split(":", 2);
            String value = p.length < 2 ? "" : p[1].strip();
            try {
                switch (p[0].strip().toLowerCase(Locale.ROOT)) {
                    case "status" -> status = Integer.parseInt(value);
                    case "delay" -> delay = Integer.parseInt(value);
                    case "file" -> file = value;
                    default -> throw wrong(at, "expected status, delay or file. What it answers goes after an empty line");
                }
            } catch (NumberFormatException e) {
                throw wrong(at, "\"" + value + "\" is not a number");
            }
        }
        String body = String.join("\n", List.of(lines).subList(Math.min(at + 1, to), to)).strip();
        return new Response(first[0], first[1], status, delay, body.getBytes(StandardCharsets.UTF_8), file);
    }

    private static IOException wrong(int line, String why) {
        return new IOException(FILE + ":" + (line + 1) + "  " + why);
    }
}
