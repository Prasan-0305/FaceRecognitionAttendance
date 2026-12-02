package ui;

import org.opencv.core.Mat;
import org.opencv.videoio.VideoCapture;
import util.MatUtil;
import util.OpenCvLoader;

import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;

/**
 * Live webcam view embedded in a Swing panel. A daemon thread reads frames, hands each one to a
 * FrameHandler (which may run face detection/recognition and returns boxes to draw) and repaints.
 * The handler runs on the camera thread, NOT the Swing thread.
 */
public class CameraPanel extends JPanel {

    public interface FrameHandler {
        List<Overlay> onFrame(Mat bgrFrame);
    }

    public record Overlay(Rectangle box, String label, Color color) {
    }

    private volatile BufferedImage current;
    private volatile String message = "Camera is off";
    private volatile AtomicBoolean activeFlag = new AtomicBoolean(false);
    private Thread thread;

    public CameraPanel() {
        setPreferredSize(new Dimension(640, 480));
        setBackground(Color.BLACK);
    }

    public synchronized void start(int cameraIndex, FrameHandler handler, Consumer<String> onError) {
        stop();
        AtomicBoolean flag = new AtomicBoolean(true);
        activeFlag = flag;
        message = "Starting camera...";
        repaint();
        thread = new Thread(() -> loop(flag, cameraIndex, handler, onError), "camera-thread");
        thread.setDaemon(true);
        thread.start();
    }

    public synchronized void stop() {
        activeFlag.set(false);
        Thread t = thread;
        thread = null;
        if (t != null && t != Thread.currentThread()) {
            try {
                t.join(2000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        current = null;
        message = "Camera is off";
        repaint();
    }

    private void loop(AtomicBoolean flag, int cameraIndex, FrameHandler handler, Consumer<String> onError) {
        VideoCapture capture = null;
        Mat frame = null;
        try {
            OpenCvLoader.load();
            capture = new VideoCapture(cameraIndex);
            if (!capture.isOpened()) {
                report(onError, "Could not open camera #" + cameraIndex
                        + ". Is it connected and not used by another app?");
                return;
            }
            frame = new Mat();
            int failures = 0;
            while (flag.get()) {
                if (!capture.read(frame) || frame.empty()) {
                    if (++failures > 100) {
                        report(onError, "The camera stopped delivering frames.");
                        return;
                    }
                    Thread.sleep(20);
                    continue;
                }
                failures = 0;
                List<Overlay> overlays = handle(handler, frame);
                BufferedImage image = MatUtil.toBufferedImage(frame);
                drawOverlays(image, overlays);
                current = image;
                repaint();
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (Throwable t) {
            report(onError, "Camera error: " + t);
        } finally {
            if (capture != null) {
                capture.release();
            }
            if (frame != null) {
                frame.release();
            }
            if (activeFlag == flag) {
                current = null;
                message = "Camera is off";
                repaint();
            }
        }
    }

    private static List<Overlay> handle(FrameHandler handler, Mat frame) {
        try {
            List<Overlay> overlays = handler.onFrame(frame);
            return overlays == null ? List.of() : overlays;
        } catch (Exception e) {
            e.printStackTrace();
            return List.of();
        }
    }

    private static void report(Consumer<String> onError, String text) {
        SwingUtilities.invokeLater(() -> onError.accept(text));
    }

    private static void drawOverlays(BufferedImage image, List<Overlay> overlays) {
        if (overlays.isEmpty()) {
            return;
        }
        Graphics2D g = image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 16));
        FontMetrics fm = g.getFontMetrics();
        for (Overlay o : overlays) {
            g.setColor(o.color());
            g.setStroke(new BasicStroke(3));
            g.drawRect(o.box().x, o.box().y, o.box().width, o.box().height);
            String label = o.label();
            if (label != null && !label.isEmpty()) {
                int textW = fm.stringWidth(label) + 10;
                int textH = fm.getHeight() + 4;
                int y = Math.max(0, o.box().y - textH);
                g.fillRect(o.box().x, y, textW, textH);
                g.setColor(Color.BLACK);
                g.drawString(label, o.box().x + 5, y + fm.getAscent() + 2);
            }
        }
        g.dispose();
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        Graphics2D g = (Graphics2D) graphics.create();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        BufferedImage img = current;
        if (img == null) {
            g.setColor(Color.LIGHT_GRAY);
            g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 16));
            FontMetrics fm = g.getFontMetrics();
            String text = message;
            g.drawString(text, (getWidth() - fm.stringWidth(text)) / 2, getHeight() / 2);
        } else {
            double scale = Math.min((double) getWidth() / img.getWidth(), (double) getHeight() / img.getHeight());
            int w = (int) (img.getWidth() * scale);
            int h = (int) (img.getHeight() * scale);
            g.drawImage(img, (getWidth() - w) / 2, (getHeight() - h) / 2, w, h, null);
        }
        g.dispose();
    }
}
