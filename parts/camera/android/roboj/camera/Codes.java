package roboj.camera;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.BinaryBitmap;
import com.google.zxing.DecodeHintType;
import com.google.zxing.MultiFormatReader;
import com.google.zxing.NotFoundException;
import com.google.zxing.PlanarYUVLuminanceSource;
import com.google.zxing.common.HybridBinarizer;
import java.nio.ByteBuffer;
import java.util.List;
import java.util.Map;

/** Finds a code in an image of the camera. The same kinds as on iPhone. */
final class Codes {
    private final MultiFormatReader reader = new MultiFormatReader();
    private byte[] row = {}, upright = {};

    Codes() {
        reader.setHints(Map.of(DecodeHintType.POSSIBLE_FORMATS, List.of(BarcodeFormat.QR_CODE, BarcodeFormat.EAN_13, BarcodeFormat.EAN_8, BarcodeFormat.UPC_A, BarcodeFormat.UPC_E, BarcodeFormat.CODE_128)));
    }

    /** {@code light} has the brightness of each point. {@code turn} is how much the image is turned to the left. Null if there is no code. */
    String read(ByteBuffer light, int stride, int width, int height, int turn) {
        boolean lying = turn % 180 != 0;
        int w = lying ? height : width, h = lying ? width : height;
        if (upright.length != w * h) upright = new byte[w * h];
        if (row.length != width) row = new byte[width];
        for (int y = 0; y < height; y++) {
            light.position(y * stride);
            light.get(row, 0, width);
            // Barcodes are read along the lines, so the image has to be as the person sees it.
            switch (turn) {
                case 90 -> { for (int x = 0; x < width; x++) upright[x * w + w - 1 - y] = row[x]; }
                case 180 -> { for (int x = 0; x < width; x++) upright[(h - 1 - y) * w + w - 1 - x] = row[x]; }
                case 270 -> { for (int x = 0; x < width; x++) upright[(h - 1 - x) * w + y] = row[x]; }
                default -> System.arraycopy(row, 0, upright, y * w, width);
            }
        }
        try {
            return reader.decodeWithState(new BinaryBitmap(new HybridBinarizer(new PlanarYUVLuminanceSource(upright, w, h, 0, 0, w, h, false)))).getText();
        } catch (NotFoundException e) {
            return null;
        } finally {
            reader.reset();
        }
    }
}
