package roboj.map;

import roboj.platform.Services;

/** Tiles that come inside the app, in {@code res/}. */
final class ResourceTiles implements TileSource {
    private final Template template;

    ResourceTiles(String path) {
        template = new Template(path);
    }

    @Override
    public byte[] tile(int z, int x, int y) {
        return Services.platform().resources().read(template.fill(z, x, y));
    }
}
