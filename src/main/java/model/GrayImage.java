package model;

import java.awt.Graphics2D;
import java.awt.image.BufferedImage;

/** Immutable 8-bit grayscale image (row-major). Independent of OpenCV so it is easy to test. */
public final class GrayImage {

    private final int width;
    private final int height;
    private final byte[] pixels;

    public GrayImage(int width, int height, byte[] pixels) {
        if (width <= 0 || height <= 0 || pixels.length != width * height) {
            throw new IllegalArgumentException("Pixel buffer does not match " + width + "x" + height);
        }
        this.width = width;
        this.height = height;
        this.pixels = pixels;
    }

    public int width() {
        return width;
    }

    public int height() {
        return height;
    }

    /** @return pixel value 0..255 */
    public int get(int x, int y) {
        return pixels[y * width + x] & 0xFF;
    }

    public void set(int x, int y, byte value) {
        pixels[y * width + x] = value;
    }

    public BufferedImage toBufferedImage() {
        BufferedImage img = new BufferedImage(width, height, BufferedImage.TYPE_BYTE_GRAY);
        img.getRaster().setDataElements(0, 0, width, height, pixels);
        return img;
    }

    public static GrayImage fromBufferedImage(BufferedImage src) {
        BufferedImage gray = src;
        if (src.getType() != BufferedImage.TYPE_BYTE_GRAY) {
            gray = new BufferedImage(src.getWidth(), src.getHeight(), BufferedImage.TYPE_BYTE_GRAY);
            Graphics2D g = gray.createGraphics();
            g.drawImage(src, 0, 0, null);
            g.dispose();
        }
        byte[] data = new byte[gray.getWidth() * gray.getHeight()];
        gray.getRaster().getDataElements(0, 0, gray.getWidth(), gray.getHeight(), data);
        return new GrayImage(gray.getWidth(), gray.getHeight(), data);
    }
}
