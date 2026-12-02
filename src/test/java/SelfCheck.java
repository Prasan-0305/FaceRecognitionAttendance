import model.GrayImage;
import model.Student;
import service.FaceDetector;
import service.FaceStore;
import service.LbphRecognizer;
import util.PasswordUtil;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Random;

/**
 * Camera-free, database-free sanity checks. Run after building:
 *   java -cp target/classes:target/test-classes SelfCheck
 */
public class SelfCheck {

    private static int failures = 0;

    public static void main(String[] args) throws Exception {
        passwords();
        studentIds();
        faceStore();
        eyes();
        faceAcceptance();
        recognition();
        System.out.println(failures == 0 ? "\nALL CHECKS PASSED" : "\n" + failures + " CHECK(S) FAILED");
        System.exit(failures == 0 ? 0 : 1);
    }

    private static void check(String name, boolean ok) {
        System.out.println((ok ? "  [ok]   " : "  [FAIL] ") + name);
        if (!ok) failures++;
    }

    private static void passwords() {
        System.out.println("Passwords");
        String h1 = PasswordUtil.hash("admin123");
        String h2 = PasswordUtil.hash("admin123");
        check("correct password verifies", PasswordUtil.verify("admin123", h1));
        check("wrong password rejected", !PasswordUtil.verify("admin124", h1));
        check("same password gives different salted hashes", !h1.equals(h2));
        check("plain text is not accepted as a stored hash", !PasswordUtil.verify("admin123", "admin123"));
        check("garbage stored value rejected", !PasswordUtil.verify("x", "pbkdf2$abc$!!$??"));
    }

    private static void studentIds() {
        System.out.println("Student IDs");
        check("S101 is valid", Student.isValidStudentId("S101"));
        check("path traversal rejected", !Student.isValidStudentId("../etc"));
        check("slash rejected", !Student.isValidStudentId("a/b"));
        check("empty rejected", !Student.isValidStudentId(""));
        check("too long rejected", !Student.isValidStudentId("x".repeat(31)));
    }

    private static void faceStore() throws Exception {
        System.out.println("Face store");
        Path dir = Files.createTempDirectory("faces-selfcheck");
        FaceStore store = new FaceStore(dir);
        GrayImage img = texture(new Random(1), 100);
        for (int i = 0; i < 3; i++) store.save("S1", i, img);
        check("count after saving 3", store.count("S1") == 3);
        check("round-trip keeps pixels", identical(img, store.load("S1").get(0)));
        boolean threw = false;
        try { store.save("../evil", 0, img); } catch (IllegalArgumentException e) { threw = true; }
        check("invalid id cannot escape the faces folder", threw);
        store.delete("S1");
        check("delete removes samples", store.count("S1") == 0 && !Files.exists(dir.resolve("S1")));
        Files.deleteIfExists(dir);
    }

    private static void eyes() throws Exception {
        System.out.println("Eyes");
        FaceDetector detector = new FaceDetector();
        GrayImage eyeFace = new GrayImage(100, 100, new byte[100 * 100]);
        for (int y = 25; y < 40; y++) {
            for (int x = 22; x < 38; x++) {
                eyeFace.set(x, y, (byte) 0);
            }
            for (int x = 62; x < 78; x++) {
                eyeFace.set(x, y, (byte) 0);
            }
        }
        var eyeBoxes = detector.detectEyes(eyeFace);
        check("left and right eyes detected", eyeBoxes.size() == 2);
        check("eyes appear left-to-right", eyeBoxes.get(0).x < eyeBoxes.get(1).x);
    }

    private static void faceAcceptance() throws Exception {
        System.out.println("Face acceptance");
        FaceDetector detector = new FaceDetector();
        GrayImage flatFace = new GrayImage(100, 100, new byte[100 * 100]);
        for (int y = 0; y < 100; y++) {
            for (int x = 0; x < 100; x++) {
                flatFace.set(x, y, (byte) 170);
            }
        }
        check("face without obvious eye contrast is still accepted", detector.shouldAcceptFace(flatFace));
    }

    private static void recognition() {
        System.out.println("Recognition");
        Random rnd = new Random(42);
        GrayImage[] person = new GrayImage[4];
        LbphRecognizer rec = new LbphRecognizer();
        for (int p = 0; p < person.length; p++) {
            person[p] = texture(rnd, 100);
            for (int k = 0; k < 8; k++) rec.addSample(variant(person[p], rnd), p + 1);
        }
        int correct = 0, total = 0;
        double worstGenuine = 0, bestImpostor = Double.MAX_VALUE;
        for (int p = 0; p < person.length; p++) {
            for (int k = 0; k < 10; k++) {
                LbphRecognizer.Prediction pr = rec.predict(variant(person[p], rnd));
                total++;
                if (pr.label() == p + 1) correct++;
                worstGenuine = Math.max(worstGenuine, pr.distance());
            }
        }
        for (int k = 0; k < 20; k++) {
            bestImpostor = Math.min(bestImpostor, rec.predict(texture(rnd, 100)).distance());
        }
        check("identifies enrolled people (" + correct + "/" + total + ")", correct == total);
        check(String.format("strangers are farther away than enrolled people (%.1f > %.1f)", bestImpostor, worstGenuine),
                bestImpostor > worstGenuine);
        check("untrained recogniser returns NONE", new LbphRecognizer().predict(person[0]).label() == -1);
    }

    /** Smooth pseudo-random texture: a stand-in "face" for testing without real photos. */
    private static GrayImage texture(Random rnd, int n) {
        double[][] noise = new double[n][n];
        for (double[] row : noise) for (int i = 0; i < n; i++) row[i] = rnd.nextDouble();
        byte[] px = new byte[n * n];
        for (int y = 0; y < n; y++) {
            for (int x = 0; x < n; x++) {
                double s = 0; int c = 0;
                for (int dy = -2; dy <= 2; dy++) for (int dx = -2; dx <= 2; dx++) {
                    int yy = y + dy, xx = x + dx;
                    if (yy >= 0 && yy < n && xx >= 0 && xx < n) { s += noise[yy][xx]; c++; }
                }
                px[y * n + x] = (byte) (int) (s / c * 255);
            }
        }
        return new GrayImage(n, n, px);
    }

    /** Same "person" with different brightness and sensor noise. */
    private static GrayImage variant(GrayImage base, Random rnd) {
        double gain = 0.85 + rnd.nextDouble() * 0.3, offset = rnd.nextGaussian() * 10;
        byte[] px = new byte[base.width() * base.height()];
        for (int y = 0; y < base.height(); y++) for (int x = 0; x < base.width(); x++) {
            double v = base.get(x, y) * gain + offset + rnd.nextGaussian() * 3;
            px[y * base.width() + x] = (byte) (int) Math.max(0, Math.min(255, v));
        }
        return new GrayImage(base.width(), base.height(), px);
    }

    private static boolean identical(GrayImage a, GrayImage b) {
        if (a.width() != b.width() || a.height() != b.height()) return false;
        for (int y = 0; y < a.height(); y++) for (int x = 0; x < a.width(); x++) if (a.get(x, y) != b.get(x, y)) return false;
        return true;
    }
}
