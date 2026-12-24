package roboj.map;

import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import roboj.platform.Disk;
import roboj.platform.Services;

/**
 * Tiles already downloaded, in the phone's cache folder: the system can delete them if it needs the
 * space. When they take up too much, the ones that have gone unused the longest are deleted.
 */
final class TileCache {
    static final long LIMIT = 60L << 20;
    private static final long FRESH = 7L * 24 * 3600 * 1000;
    private static final int HEADER = 8;
    private static final Map<String, TileCache> ALL = new HashMap<>();

    static {
        // Another phone: in the simulator's reload, or in the next test.
        Services.onInstall(() -> {
            synchronized (ALL) {
                ALL.values().forEach(TileCache::forget);
            }
        });
    }

    static TileCache of(String address) {
        synchronized (ALL) {
            return ALL.computeIfAbsent(address, a -> new TileCache("tiles/" + Integer.toHexString(a.hashCode()), LIMIT));
        }
    }

    /** Each file starts with the moment it was downloaded. */
    record Entry(long time, byte[] data) {
        boolean fresh() {
            return System.currentTimeMillis() - time < FRESH;
        }
    }

    private final String folder;
    private final long limit;
    /** Size of each one, from the least recently used. Null until the folder is read. */
    private LinkedHashMap<String, Integer> sizes;
    private long total;

    TileCache(String folder, long limit) {
        this.folder = folder;
        this.limit = limit;
    }

    private static Disk disk() {
        return Services.platform().cache();
    }

    private synchronized void forget() {
        sizes = null;
        total = 0;
    }

    private void load() {
        if (sizes != null) return;
        sizes = new LinkedHashMap<>(64, 0.75f, true);
        for (String file : disk().list(folder)) {
            // The size is in the name, so that opening the app does not read hundreds of files.
            int at = file.lastIndexOf('.');
            try {
                add(file.substring(0, at), Integer.parseInt(file.substring(at + 1)));
            } catch (RuntimeException e) {
                disk().delete(folder + "/" + file);
            }
        }
    }

    private void add(String name, int size) {
        Integer before = sizes.put(name, size);
        total += size - (before == null ? 0 : before);
    }

    private String path(String name, int size) {
        return folder + "/" + name + "." + size;
    }

    synchronized Entry get(String name) {
        load();
        Integer size = sizes.get(name);
        if (size == null) return null;
        byte[] file = disk().read(path(name, size));
        if (file == null || file.length != size) {
            remove(name);
            return null;
        }
        byte[] data = new byte[size - HEADER];
        System.arraycopy(file, HEADER, data, 0, data.length);
        return new Entry(ByteBuffer.wrap(file).getLong(), data);
    }

    synchronized void put(String name, byte[] data) {
        load();
        byte[] file = ByteBuffer.allocate(HEADER + data.length).putLong(System.currentTimeMillis()).put(data).array();
        Integer before = sizes.get(name);
        if (before != null && before != file.length) remove(name);
        try {
            disk().write(path(name, file.length), file);
        } catch (UncheckedIOException e) {
            return; // No space: the map still works, but it does not remember.
        }
        add(name, file.length);
        while (total > limit && sizes.size() > 1) remove(sizes.keySet().iterator().next());
    }

    private void remove(String name) {
        Integer size = sizes.remove(name);
        if (size == null) return;
        total -= size;
        disk().delete(path(name, size));
    }

    synchronized long total() {
        load();
        return total;
    }
}
