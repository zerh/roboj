package roboj.map;

/**
 * The background of a map, made of square images.
 *
 * <pre>new Tiles("https://tile.openstreetmap.org/{z}/{x}/{y}.png", "© OpenStreetMap contributors")</pre>
 *
 * An address without {@code https://} is a folder in {@code res/}. With {@code {r}} in the address,
 * double resolution is requested. Who publishes the tiles asks for the attribution to be visible, so
 * it is always on the map.
 */
public final class Tiles {
    private final TileSource light;
    private TileSource dark;
    private final String attribution;
    private String link;
    private int min = 0, max = 19;

    public Tiles(String address, String attribution) {
        this(source(address), attribution);
    }

    public Tiles(TileSource source, String attribution) {
        if (attribution == null || attribution.isBlank()) throw new IllegalArgumentException("Write who made the map, such as \"© OpenStreetMap contributors\"");
        this.light = source;
        this.attribution = attribution;
    }

    private static TileSource source(String address) {
        for (String part : new String[] {"{z}", "{x}", "{y}"}) {
            if (!address.contains(part)) throw new IllegalArgumentException("The address of the tiles needs " + part + ": " + address);
        }
        return address.startsWith("http") ? new WebTiles(address) : new ResourceTiles(address);
    }

    /** Other tiles for dark mode. */
    public Tiles dark(String address) {
        return dark(source(address));
    }

    public Tiles dark(TileSource source) {
        dark = source;
        return this;
    }

    /** The zooms that exist. Closer than the last one, it is enlarged. By default, from 0 to 19. */
    public Tiles zooms(int min, int max) {
        if (min < 0 || max < min || max > 24) throw new IllegalArgumentException("Zooms go from 0 to 24, and the first is the smaller one");
        this.min = min;
        this.max = max;
        return this;
    }

    /** What opens when the attribution is tapped. */
    public Tiles link(String address) {
        link = address;
        return this;
    }

    public String attribution() {
        return attribution;
    }

    public String link() {
        return link;
    }

    TileSource source(boolean inDark) {
        return inDark && dark != null ? dark : light;
    }

    int min() {
        return min;
    }

    int max() {
        return max;
    }
}
