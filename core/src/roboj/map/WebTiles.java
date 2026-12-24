package roboj.map;

import java.io.IOException;
import java.net.HttpURLConnection;
import java.net.URL;
import roboj.platform.Services;

/** Tiles from the internet. The ones already seen are kept, and are what is shown without connection. */
final class WebTiles implements TileSource {
    private final Template template;
    private final TileCache cache;

    WebTiles(String address) {
        template = new Template(address);
        cache = TileCache.of(address);
    }

    @Override
    public byte[] tile(int z, int x, int y) throws IOException {
        String name = z + "-" + x + "-" + y;
        TileCache.Entry kept = cache.get(name);
        if (kept != null && kept.fresh()) return kept.data();
        try {
            byte[] data = download(template.fill(z, x, y), kept);
            if (data != null) cache.put(name, data);
            return data;
        } catch (IOException e) {
            if (kept != null) return kept.data(); // Old is better than nothing.
            throw e;
        }
    }

    @SuppressWarnings("deprecation")
    private static byte[] download(String url, TileCache.Entry kept) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(10_000);
        c.setReadTimeout(15_000);
        // Tile servers ask each app to say who it is.
        c.setRequestProperty("User-Agent", Services.platform().appId() + " (RoboJ; +https://github.com/zerh/roboj)");
        if (kept != null) c.setIfModifiedSince(kept.time());
        try {
            int status = c.getResponseCode();
            if (status == HttpURLConnection.HTTP_NOT_MODIFIED && kept != null) return kept.data();
            if (status == 404 || status == 204) return null;
            if (status >= 400) throw new IOException("The map server answered " + status);
            try (var in = c.getInputStream()) {
                return in.readAllBytes();
            }
        } finally {
            c.disconnect();
        }
    }
}
