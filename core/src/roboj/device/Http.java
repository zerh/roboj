package roboj.device;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.function.Consumer;
import roboj.ui.Tasks;
import roboj.platform.Words;

/** Web requests in the background. The answer arrives on the UI thread. */
public final class Http {
    private Http() {}

    public static void get(String url, Consumer<String> done, Consumer<Exception> failed) {
        Tasks.run(() -> new String(send("GET", url, null), StandardCharsets.UTF_8), done, failed);
    }

    /** Sends JSON. */
    public static void post(String url, String json, Consumer<String> done, Consumer<Exception> failed) {
        Tasks.run(() -> new String(send("POST", url, json.getBytes(StandardCharsets.UTF_8)), StandardCharsets.UTF_8), done, failed);
    }

    /** Blocks: use it only inside {@link Tasks#run}. */
    @SuppressWarnings("deprecation")
    public static byte[] send(String method, String url, byte[] json) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(15_000);
        c.setReadTimeout(30_000);
        c.setRequestMethod(method);
        try {
            if (json != null) {
                c.setDoOutput(true);
                c.setRequestProperty("Content-Type", "application/json; charset=utf-8");
                try (OutputStream out = c.getOutputStream()) {
                    out.write(json);
                }
            }
            int status = c.getResponseCode();
            if (status >= 400) throw new IOException(Words.say("El servidor respondió ", "The server answered ") + status);
            try (InputStream in = c.getInputStream()) {
                return in.readAllBytes();
            }
        } finally {
            c.disconnect();
        }
    }
}
