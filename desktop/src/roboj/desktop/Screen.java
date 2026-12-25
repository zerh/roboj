package roboj.desktop;

/** The size of a phone as it is held, and what the camera and the system's bars cover on each side. */
record Screen(int width, int height, int top, int bottom, int left, int right) {
    static Screen of(Device d, boolean landscape) {
        if (!landscape) return new Screen(d.width, d.height, d.top, d.bottom, 0, 0);
        return switch (d) {
            // The iPhone hides the clock, and leaves the same margin on both sides.
            case IPHONE -> new Screen(d.height, d.width, 0, 21, d.top, d.top);
            case IPHONE_SMALL -> new Screen(d.height, d.width, 0, 0, 0, 0);
            case ANDROID, ANDROID_SMALL -> new Screen(d.height, d.width, 24, d.bottom, d.top, 0);
            case TABLET -> new Screen(d.height, d.width, d.top, d.bottom, 0, 0);
        };
    }
}
