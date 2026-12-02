package service;

import model.GrayImage;

import java.util.ArrayList;
import java.util.List;

/**
 * Local Binary Patterns Histograms face recogniser in pure Java.
 *
 * It follows OpenCV's cv::face::LBPHFaceRecognizer step by step (circular LBP with bilinear
 * sampling, grid of L1-normalised histograms, chi-square distance, 1-nearest-neighbour), so the
 * distances are comparable with OpenCV's. It is implemented here because the OpenCV Java package
 * on Maven Central does not ship the opencv_contrib "face" module.
 *
 * Usage: call addSample(...) for every training image, then predict(...) from any thread
 * (predict only reads state, so do not add samples concurrently with predictions).
 */
public final class LbphRecognizer {

    public record Prediction(int label, double distance) {
        public static final Prediction NONE = new Prediction(-1, Double.MAX_VALUE);
    }

    private final int radius;
    private final int neighbors;
    private final int gridX;
    private final int gridY;
    private final int bins;

    // Pre-computed circular sampling geometry (identical maths to OpenCV's elbp)
    private final int[] fx;
    private final int[] fy;
    private final int[] cx;
    private final int[] cy;
    private final float[] w1;
    private final float[] w2;
    private final float[] w3;
    private final float[] w4;

    private final List<float[]> histograms = new ArrayList<>();
    private final List<Integer> labels = new ArrayList<>();

    /** OpenCV defaults: radius 1, 8 neighbours, 8x8 grid. */
    public LbphRecognizer() {
        this(1, 8, 8, 8);
    }

    public LbphRecognizer(int radius, int neighbors, int gridX, int gridY) {
        if (neighbors < 1 || neighbors > 16) {
            throw new IllegalArgumentException("neighbors must be 1..16");
        }
        this.radius = radius;
        this.neighbors = neighbors;
        this.gridX = gridX;
        this.gridY = gridY;
        this.bins = 1 << neighbors;

        fx = new int[neighbors];
        fy = new int[neighbors];
        cx = new int[neighbors];
        cy = new int[neighbors];
        w1 = new float[neighbors];
        w2 = new float[neighbors];
        w3 = new float[neighbors];
        w4 = new float[neighbors];
        for (int n = 0; n < neighbors; n++) {
            float x = (float) (radius * Math.cos(2.0 * Math.PI * n / (float) neighbors));
            float y = (float) (-radius * Math.sin(2.0 * Math.PI * n / (float) neighbors));
            fx[n] = (int) Math.floor(x);
            fy[n] = (int) Math.floor(y);
            cx[n] = (int) Math.ceil(x);
            cy[n] = (int) Math.ceil(y);
            float ty = y - fy[n];
            float tx = x - fx[n];
            w1[n] = (1 - tx) * (1 - ty);
            w2[n] = tx * (1 - ty);
            w3[n] = (1 - tx) * ty;
            w4[n] = tx * ty;
        }
    }

    public void addSample(GrayImage image, int label) {
        histograms.add(histogram(image));
        labels.add(label);
    }

    public int sampleCount() {
        return histograms.size();
    }

    /** @return best label and its chi-square distance (lower = more similar); NONE if untrained. */
    public Prediction predict(GrayImage image) {
        if (histograms.isEmpty()) {
            return Prediction.NONE;
        }
        float[] query = histogram(image);
        double best = Double.MAX_VALUE;
        int bestLabel = -1;
        for (int i = 0; i < histograms.size(); i++) {
            double d = chiSquare(histograms.get(i), query);
            if (d < best) {
                best = d;
                bestLabel = labels.get(i);
            }
        }
        return new Prediction(bestLabel, best);
    }

    /** Circular LBP image of size (w-2r) x (h-2r), one code per pixel. */
    private int[] elbp(GrayImage img) {
        int w = img.width();
        int h = img.height();
        int ow = w - 2 * radius;
        int oh = h - 2 * radius;
        if (ow < gridX || oh < gridY) {
            throw new IllegalArgumentException("Image " + w + "x" + h + " is too small");
        }
        int[] out = new int[ow * oh];
        final float eps = Math.ulp(1.0f); // FLT_EPSILON
        for (int n = 0; n < neighbors; n++) {
            for (int i = radius; i < h - radius; i++) {
                for (int j = radius; j < w - radius; j++) {
                    float center = img.get(j, i);
                    float t = w1[n] * img.get(j + fx[n], i + fy[n])
                            + w2[n] * img.get(j + cx[n], i + fy[n])
                            + w3[n] * img.get(j + fx[n], i + cy[n])
                            + w4[n] * img.get(j + cx[n], i + cy[n]);
                    if (t > center || Math.abs(t - center) < eps) {
                        out[(i - radius) * ow + (j - radius)] |= 1 << n;
                    }
                }
            }
        }
        return out;
    }

    /** Concatenated per-cell histograms, each L1-normalised. */
    private float[] histogram(GrayImage img) {
        int ow = img.width() - 2 * radius;
        int oh = img.height() - 2 * radius;
        int[] lbp = elbp(img);
        int cellW = ow / gridX;
        int cellH = oh / gridY;
        float area = cellW * cellH;
        float[] hist = new float[gridX * gridY * bins];
        for (int gy = 0; gy < gridY; gy++) {
            for (int gx = 0; gx < gridX; gx++) {
                int base = (gy * gridX + gx) * bins;
                for (int y = gy * cellH; y < (gy + 1) * cellH; y++) {
                    for (int x = gx * cellW; x < (gx + 1) * cellW; x++) {
                        hist[base + lbp[y * ow + x]]++;
                    }
                }
                for (int b = 0; b < bins; b++) {
                    hist[base + b] /= area;
                }
            }
        }
        return hist;
    }

    /** Same as OpenCV's HISTCMP_CHISQR_ALT: 2 * sum((a-b)^2 / (a+b)). */
    private static double chiSquare(float[] a, float[] b) {
        final double eps = Math.ulp(1.0); // DBL_EPSILON
        double sum = 0;
        for (int i = 0; i < a.length; i++) {
            double x = a[i];
            double y = b[i];
            double denom = x + y;
            if (Math.abs(denom) > eps) {
                double diff = x - y;
                sum += diff * diff / denom;
            }
        }
        return 2 * sum;
    }
}
