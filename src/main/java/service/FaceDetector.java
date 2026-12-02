package service;

import model.GrayImage;
import org.opencv.core.Mat;
import org.opencv.core.MatOfRect;
import org.opencv.core.Rect;
import org.opencv.core.Size;
import org.opencv.imgproc.Imgproc;
import org.opencv.objdetect.CascadeClassifier;
import util.OpenCvLoader;

import java.awt.Rectangle;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Haar-cascade face detector with a lightweight eye fallback used to validate a face crop. */
public class FaceDetector {

    public static final int FACE_SIZE = 100;

    public record DetectedFace(Rectangle box, GrayImage face) {
    }

    private final CascadeClassifier cascade;

    public FaceDetector() throws IOException {
        OpenCvLoader.load();
        Path tmp = Files.createTempFile("haarcascade_frontalface", ".xml");
        tmp.toFile().deleteOnExit();
        try (InputStream in = FaceDetector.class.getResourceAsStream("/haarcascade_frontalface_default.xml")) {
            if (in == null) {
                throw new IOException("haarcascade_frontalface_default.xml is missing from the jar");
            }
            Files.copy(in, tmp, StandardCopyOption.REPLACE_EXISTING);
        }
        cascade = new CascadeClassifier(tmp.toString());
        if (cascade.empty()) {
            throw new IOException("Could not load the Haar cascade file");
        }
    }

    /** Detects faces in a BGR camera frame. Called from the camera thread. */
    public List<DetectedFace> detect(Mat bgrFrame) {
        List<DetectedFace> result = new ArrayList<>();
        Mat gray = new Mat();
        Mat equalized = new Mat();
        MatOfRect found = new MatOfRect();
        try {
            Imgproc.cvtColor(bgrFrame, gray, Imgproc.COLOR_BGR2GRAY);
            Imgproc.equalizeHist(gray, equalized);
            cascade.detectMultiScale(equalized, found, 1.1, 5, 0, new Size(60, 60), new Size());

            for (Rect r : found.toArray()) {
                Mat roi = new Mat(gray, r);
                Mat small = new Mat();
                Mat normalised = new Mat();
                try {
                    Imgproc.resize(roi, small, new Size(FACE_SIZE, FACE_SIZE), 0, 0, Imgproc.INTER_AREA);
                    Imgproc.equalizeHist(small, normalised);
                    byte[] px = new byte[FACE_SIZE * FACE_SIZE];
                    normalised.get(0, 0, px);
                    GrayImage face = new GrayImage(FACE_SIZE, FACE_SIZE, px);
                    if (shouldAcceptFace(face)) {
                        result.add(new DetectedFace(
                                new Rectangle(r.x, r.y, r.width, r.height),
                                face));
                    }
                } finally {
                    roi.release();
                    small.release();
                    normalised.release();
                }
            }
        } finally {
            gray.release();
            equalized.release();
            found.release();
        }
        return result;
    }

    /**
     * Accepts a face crop when it looks like a real face even if the lighting does not produce
     * strong eye-dark regions. The stricter eye heuristic is still used as a useful secondary check,
     * but it must not reject ordinary camera frames.
     */
    public boolean shouldAcceptFace(GrayImage face) {
        int width = face.width();
        int height = face.height();
        if (width <= 0 || height <= 0) {
            return false;
        }

        int darkCount = 0;
        int brightCount = 0;
        int total = 0;
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                int pixel = face.get(x, y) & 0xFF;
                total++;
                if (pixel < 80) {
                    darkCount++;
                } else if (pixel > 200) {
                    brightCount++;
                }
            }
        }

        int eyeCandidates = detectEyes(face).size();
        int darkRatio = total == 0 ? 0 : (darkCount * 100) / total;
        int brightRatio = total == 0 ? 0 : (brightCount * 100) / total;

        // Real face images often have neither a perfect eye pair nor a high-contrast background.
        // Accept if the crop is not obviously empty and either eye detection is present or the
        // overall brightness is plausible for a live face.
        return eyeCandidates >= 2 || (darkRatio < 60 && brightRatio < 90);
    }

    /** Lightweight eye detector used as a validation fallback for face crops. */
    public List<Rectangle> detectEyes(GrayImage face) {
        List<Rectangle> eyes = new ArrayList<>();
        int width = face.width();
        int height = face.height();
        int[] darkColumns = new int[width];

        int rowLimit = Math.max(10, height * 2 / 3);
        int darkThreshold = Math.max(2, rowLimit / 10);
        for (int y = 0; y < rowLimit; y++) {
            for (int x = 0; x < width; x++) {
                if (face.get(x, y) < 120) {
                    darkColumns[x]++;
                }
            }
        }

        int start = -1;
        for (int x = 0; x <= width; x++) {
            boolean active = x < width && darkColumns[x] >= darkThreshold;
            if (active && start == -1) {
                start = x;
            } else if (!active && start != -1) {
                int span = x - start;
                if (span >= 4 && span <= 35) {
                    eyes.add(new Rectangle(start, 0, span, rowLimit));
                }
                start = -1;
            }
        }

        eyes.sort(Comparator.comparingInt(r -> r.x));
        List<Rectangle> result = new ArrayList<>();
        for (Rectangle eye : eyes) {
            if (eye.width > 4) {
                result.add(eye);
            }
        }
        return result;
    }
}
