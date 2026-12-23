package roboj.desktop;

import java.awt.Graphics2D;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import javax.imageio.ImageIO;
import roboj.platform.Bitmap;

/** Imagen de escritorio. */
record AwtBitmap(BufferedImage image) implements Bitmap {
    @Override
    public int width() {
        return image.getWidth();
    }

    @Override
    public int height() {
        return image.getHeight();
    }

    static Bitmap decode(byte[] data, int maxSide) {
        try {
            BufferedImage img = ImageIO.read(new ByteArrayInputStream(data));
            if (img == null) return null;
            img = upright(img, orientation(data));
            // Reducir a la mitad varias veces conserva mejor el detalle que un solo salto.
            double scale = Math.min(1, (double) maxSide / Math.max(img.getWidth(), img.getHeight()));
            int w = Math.max(1, (int) Math.round(img.getWidth() * scale)), h = Math.max(1, (int) Math.round(img.getHeight() * scale));
            while (img.getWidth() > w || img.getHeight() > h) img = resize(img, Math.max(w, img.getWidth() / 2), Math.max(h, img.getHeight() / 2));
            return new AwtBitmap(img);
        } catch (IOException e) {
            return null;
        }
    }

    private static BufferedImage resize(BufferedImage img, int w, int h) {
        BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = out.createGraphics();
        AwtCanvas.hints(g);
        g.drawImage(img, 0, 0, w, h, null);
        g.dispose();
        return out;
    }

    private static BufferedImage upright(BufferedImage img, int orientation) {
        int turns = switch (orientation) {
            case 3 -> 2;
            case 6 -> 1;
            case 8 -> 3;
            default -> 0;
        };
        if (turns == 0) return img;
        int w = img.getWidth(), h = img.getHeight(), nw = turns == 2 ? w : h, nh = turns == 2 ? h : w;
        BufferedImage out = new BufferedImage(nw, nh, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = out.createGraphics();
        AffineTransform t = AffineTransform.getTranslateInstance(nw / 2.0, nh / 2.0);
        t.quadrantRotate(turns);
        t.translate(-w / 2.0, -h / 2.0);
        g.drawImage(img, t, null);
        g.dispose();
        return out;
    }

    /** Giro con que el teléfono guardó la foto (etiqueta EXIF 0x0112); 1 si no lo dice. */
    static int orientation(byte[] d) {
        int i = 2;
        while (d.length > i + 4 && (d[0] & 255) == 0xFF && (d[1] & 255) == 0xD8 && (d[i] & 255) == 0xFF) {
            int length = (d[i + 2] & 255) << 8 | d[i + 3] & 255;
            if ((d[i + 1] & 255) == 0xE1 && i + 18 < d.length && d[i + 4] == 'E' && d[i + 5] == 'x') {
                int tiff = i + 10;
                boolean little = d[tiff] == 'I';
                int ifd = tiff + (int) read(d, tiff + 4, 4, little), count = (int) read(d, ifd, 2, little);
                for (int n = 0; n < count; n++) {
                    int entry = ifd + 2 + n * 12;
                    if (read(d, entry, 2, little) == 0x0112) return (int) read(d, entry + 8, 2, little);
                }
                return 1;
            }
            i += 2 + length;
        }
        return 1;
    }

    private static long read(byte[] d, int at, int size, boolean little) {
        if (at < 0 || at + size > d.length) return 0;
        long v = 0;
        for (int k = 0; k < size; k++) v = v << 8 | d[at + (little ? size - 1 - k : k)] & 255;
        return v;
    }
}
