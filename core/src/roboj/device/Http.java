package roboj.device;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.function.Consumer;
import roboj.ui.Tasks;

/** Peticiones web en segundo plano. La respuesta llega en el hilo de la interfaz. */
public final class Http {
    private Http() {}

    public static void get(String url, Consumer<String> done, Consumer<Exception> failed) {
        Tasks.run(() -> new String(send("GET", url, null), StandardCharsets.UTF_8), done, failed);
    }

    /** Envía JSON. */
    public static void post(String url, String json, Consumer<String> done, Consumer<Exception> failed) {
        Tasks.run(() -> new String(send("POST", url, json.getBytes(StandardCharsets.UTF_8)), StandardCharsets.UTF_8), done, failed);
    }

    /** Bloquea: úsalo solo dentro de {@link Tasks#run}. */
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
            if (status >= 400) throw new IOException("El servidor respondió " + status);
            try (InputStream in = c.getInputStream()) {
                return in.readAllBytes();
            }
        } finally {
            c.disconnect();
        }
    }
}
