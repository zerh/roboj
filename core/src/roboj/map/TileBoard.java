package roboj.map;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import roboj.platform.Bitmap;
import roboj.platform.Services;
import roboj.ui.Canvas;
import roboj.ui.Tasks;

/**
 * Loads and draws the tiles of a map. While one arrives, the ones already here from another zoom take
 * its place, so there are no gaps. Used by {@link roboj.ui.MapView}; apps do not need it.
 */
public final class TileBoard {
    private static final int AT_ONCE = 4, IN_MEMORY = 72, LEVELS_UP = 6;
    private static final long RETRY = 8_000;

    private record Key(int z, int x, int y) {
        Key parent() {
            return new Key(z - 1, x >> 1, y >> 1);
        }
    }

    /** One tile. It is also the owner of its layer on the GPU. */
    private static final class Tile {
        final Key key;
        final Bitmap image;

        Tile(Key key, Bitmap image) {
            this.key = key;
            this.image = image;
        }
    }

    /** A tile on one of the copies of the world. */
    private record Place(Tile tile, int world) {}

    private final Tiles tiles;
    private final Runnable changed;
    private final Map<Key, Tile> ready = new LinkedHashMap<>(64, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<Key, Tile> e) {
            return size() > IN_MEMORY;
        }
    };
    private final Set<Key> loading = new HashSet<>(), nothing = new HashSet<>();
    private final Map<Key, Long> failed = new HashMap<>();
    /** The layer of each repeated tile, when the world is seen more than once. */
    private final Map<Place, Object> copies = new HashMap<>();
    private List<Key> wanted = List.of();
    private TileSource source;
    private String reason;

    /** {@code changed} runs on the UI thread when there is something new to draw. */
    public TileBoard(Tiles tiles, Runnable changed) {
        this.tiles = tiles;
        this.changed = changed;
    }

    public Tiles tiles() {
        return tiles;
    }

    /** Whether something that should be seen could not be loaded. */
    public boolean missing() {
        for (Key k : wanted) if (failed.containsKey(k) && !ready.containsKey(k)) return true;
        return false;
    }

    /** Milliseconds until it is worth trying again. */
    public long retryIn() {
        return RETRY;
    }

    public void paint(Canvas c, Camera camera, boolean dark) {
        TileSource now = tiles.source(dark);
        if (now != source) {
            source = now;
            ready.clear();
            failed.clear();
            nothing.clear();
            loading.clear();
            copies.clear();
        }
        int z = Math.max(tiles.min(), Math.min(tiles.max(), (int) Math.round(camera.zoom())));
        if (camera.zoom() < tiles.min() - 1) return; // It would take hundreds of tiles.
        int count = 1 << z;
        double side = camera.scale() / count;
        int left = (int) Math.floor(camera.left() / side), right = (int) Math.floor((camera.left() + camera.width()) / side);
        int top = Math.max(0, (int) Math.floor(camera.top() / side)), bottom = Math.min(count - 1, (int) Math.floor((camera.top() + camera.height()) / side));

        List<Key> need = new ArrayList<>();
        Map<Integer, Set<Place>> levels = new java.util.TreeMap<>();
        for (int y = top; y <= bottom; y++) {
            for (int x = left; x <= right; x++) {
                int world = Math.floorDiv(x, count);
                Key k = new Key(z, Math.floorMod(x, count), y);
                Tile t = ready.get(k);
                if (t != null) {
                    levels.computeIfAbsent(z, i -> new java.util.LinkedHashSet<>()).add(new Place(t, world));
                    continue;
                }
                need.add(k);
                instead(k, world, levels);
            }
        }
        double cx = (left + right) / 2.0, cy = (top + bottom) / 2.0;
        // From the center outwards.
        need.sort((a, b) -> Double.compare(far(a, cx, cy, count), far(b, cx, cy, count)));
        wanted = need;
        for (Set<Place> level : levels.values()) for (Place p : level) draw(c, camera, p);
        if (copies.size() > IN_MEMORY) copies.clear();
        load();
    }

    private static double far(Key k, double cx, double cy, int count) {
        double dx = Math.abs(k.x - cx) % count;
        return Math.hypot(Math.min(dx, count - dx), k.y - cy);
    }

    /** What to show while {@code k} is missing: a bigger one that contains it, or the four inside. */
    private void instead(Key k, int world, Map<Integer, Set<Place>> levels) {
        Key up = k;
        for (int i = 0; i < LEVELS_UP && up.z > 0; i++) {
            up = up.parent();
            Tile t = ready.get(up);
            if (t == null) continue;
            levels.computeIfAbsent(up.z, n -> new java.util.LinkedHashSet<>()).add(new Place(t, world));
            break;
        }
        for (int i = 0; i < 4; i++) {
            Tile t = ready.get(new Key(k.z + 1, k.x * 2 + (i & 1), k.y * 2 + (i >> 1)));
            if (t != null) levels.computeIfAbsent(k.z + 1, n -> new java.util.LinkedHashSet<>()).add(new Place(t, world));
        }
    }

    private void draw(Canvas c, Camera camera, Place p) {
        Key k = p.tile.key;
        double side = camera.scale() / (1 << k.z);
        c.save();
        c.translate((float) ((k.x + (double) p.world * (1 << k.z)) * side - camera.left()), (float) (k.y * side - camera.top()));
        c.scale((float) (side / Camera.TILE));
        c.beginLayer(p.world == 0 ? p.tile : copies.computeIfAbsent(p, x -> new Object()));
        // A little bigger, so that rounding does not leave a line between two.
        c.image(p.tile.image, 0, 0, Camera.TILE + 0.5f, Camera.TILE + 0.5f);
        c.endLayer();
        c.restore();
    }

    // ---- loading ----

    private void load() {
        long now = System.currentTimeMillis();
        for (Key k : wanted) {
            if (loading.size() >= AT_ONCE) return;
            if (loading.contains(k) || nothing.contains(k) || ready.containsKey(k)) continue;
            Long at = failed.get(k);
            if (at != null && now - at < RETRY) continue;
            request(k);
        }
    }

    private void request(Key k) {
        TileSource from = source;
        loading.add(k);
        Tasks.run(() -> {
            byte[] data = from.tile(k.z, k.x, k.y);
            if (data == null) return null;
            Bitmap b = Services.platform().images().decode(data, 1024);
            if (b == null) throw new java.io.IOException("Tile " + k.z + "/" + k.x + "/" + k.y + " is not an image");
            return b;
        }, image -> {
            if (from != source) return;
            loading.remove(k);
            failed.remove(k);
            if (image == null) nothing.add(k);
            else ready.put(k, new Tile(k, image));
            changed.run();
        }, error -> {
            if (from != source) return;
            loading.remove(k);
            failed.put(k, System.currentTimeMillis());
            // Once for each reason: without connection they would be hundreds of lines.
            if (!String.valueOf(error.getMessage()).equals(reason)) {
                reason = String.valueOf(error.getMessage());
                System.err.println("RoboJ: could not load the map: " + reason);
            }
            changed.run();
        });
    }
}
