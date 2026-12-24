package roboj.map;

import java.io.IOException;
import java.util.List;
import java.util.zip.CRC32;
import roboj.data.Files;
import roboj.platform.Platform;
import roboj.platform.Services;
import roboj.platform.SqlConnection;

/**
 * A whole map in one {@code .mbtiles} file, to use without connection. It is looked for in
 * {@code res/} and then in {@link Files}, where the app may have downloaded it.
 *
 * <pre>new Tiles(new MbTiles("santiago.mbtiles"), "© OpenStreetMap contributors")</pre>
 *
 * Only maps made of images: those of type {@code pbf} are drawings that need another program.
 */
public final class MbTiles implements TileSource {
    private final String name;
    private Platform owner;
    private SqlConnection db;

    public MbTiles(String name) {
        this.name = name;
    }

    @Override
    public synchronized byte[] tile(int z, int x, int y) throws IOException {
        open();
        // In this format, y counts from the south.
        List<Object[]> found = db.query("SELECT tile_data FROM tiles WHERE zoom_level = ? AND tile_column = ? AND tile_row = ?",
                new Object[] {(long) z, (long) x, (1L << z) - 1 - y}).values();
        return found.isEmpty() ? null : (byte[]) found.get(0)[0];
    }

    private void open() throws IOException {
        Platform now = Services.platform();
        if (db != null && owner == now) return;
        byte[] data = now.resources().read(name);
        if (data == null) data = Files.read(name);
        if (data == null) throw new IOException("There is no " + name + " in res/ or in Files");
        CRC32 sum = new CRC32();
        sum.update(data);
        String installed = "map-" + name.replaceAll("\\W+", "-"), mark = "maps/" + installed;
        String version = data.length + "-" + sum.getValue();
        byte[] before = now.disk().read(mark);
        // SQLite needs a file of its own, and what is in res/ may be inside the app's package.
        if (before == null || !version.equals(new String(before, "US-ASCII"))) {
            now.databases().install(installed, data);
            now.disk().write(mark, version.getBytes("US-ASCII"));
        }
        SqlConnection opened = now.databases().open(installed);
        for (Object[] row : opened.query("SELECT value FROM metadata WHERE name = 'format'", new Object[0]).values()) {
            if (!"pbf".equals(row[0])) continue;
            opened.close();
            throw new IOException(name + " is a vector map (pbf). RoboJ needs one made of images: png, jpg or webp");
        }
        db = opened;
        owner = now;
    }
}
