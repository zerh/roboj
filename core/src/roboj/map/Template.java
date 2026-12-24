package roboj.map;

/** Writes the numbers of a tile in an address such as {@code https://…/{z}/{x}/{y}.png}. */
record Template(String address) {
    String fill(int z, int x, int y) {
        return address.replace("{z}", "" + z).replace("{x}", "" + x).replace("{y}", "" + y)
                .replace("{r}", "@2x").replace("{s}", "" + "abc".charAt((x + y) % 3));
    }
}
