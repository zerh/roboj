package roboj.desktop;

/** Approximate sizes of common phones, in points. */
enum Device {
    IPHONE("iPhone", 393, 852, 54, 30, 46, true),
    IPHONE_SMALL("Small iPhone", 375, 667, 20, 0, 18, true),
    ANDROID("Android", 412, 892, 30, 22, 34, false),
    ANDROID_SMALL("Small Android", 360, 640, 24, 14, 18, false),
    TABLET("Tablet", 834, 1112, 24, 20, 18, true);

    final String label;
    final int width, height, top, bottom;
    /** How round the corners of the screen are. */
    final int corner;
    final boolean cupertino;

    Device(String label, int width, int height, int top, int bottom, int corner, boolean cupertino) {
        this.label = label;
        this.width = width;
        this.height = height;
        this.top = top;
        this.bottom = bottom;
        this.corner = corner;
        this.cupertino = cupertino;
    }

    @Override
    public String toString() {
        return label;
    }
}
