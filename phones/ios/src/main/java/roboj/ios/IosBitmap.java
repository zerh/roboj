package roboj.ios;

import org.robovm.apple.uikit.UIImage;
import roboj.platform.Bitmap;

/** iOS image. Already respects the rotation the photo was taken with. */
final class IosBitmap implements Bitmap {
    final UIImage image;
    private final int width, height;

    IosBitmap(UIImage image) {
        this.image = image;
        width = Math.max(1, (int) image.getSize().getWidth());
        height = Math.max(1, (int) image.getSize().getHeight());
    }

    @Override public int width() { return width; }
    @Override public int height() { return height; }
}
