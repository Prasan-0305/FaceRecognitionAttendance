package ui;

import config.AppConfig;
import dao.StudentDAO;
import model.Student;
import org.opencv.core.Mat;
import service.FaceDetector;
import service.FaceStore;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.SwingUtilities;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.IOException;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

/** Enrols a student's face: grabs SAMPLES normalised face crops from the live camera. */
public class FaceCaptureFrame extends JFrame {

    private static final int SAMPLES = 30;
    private static final long INTERVAL_MS = 250;   // gap between samples so pose varies slightly

    private final StudentDAO studentDAO = new StudentDAO();
    private final FaceStore faceStore = new FaceStore(AppConfig.facesDir());
    private FaceDetector detector;

    private final CameraPanel camera = new CameraPanel();
    private final JComboBox<Student> studentBox = new JComboBox<>();
    private final JButton startButton = new JButton("Start capture");
    private final JProgressBar progress = new JProgressBar(0, SAMPLES);
    private final JLabel status = new JLabel("Select a student, then press Start.");

    private final AtomicInteger captured = new AtomicInteger();
    private volatile Student target;
    private volatile long lastSaveAt;

    public FaceCaptureFrame() {
        setTitle("Capture Face");
        setSize(700, 640);
        setLocationRelativeTo(null);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);

        JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 10));
        top.add(new JLabel("Student:"));
        top.add(studentBox);
        top.add(startButton);

        JPanel bottom = new JPanel(new BorderLayout(5, 5));
        bottom.setBorder(BorderFactory.createEmptyBorder(5, 10, 10, 10));
        progress.setStringPainted(true);
        bottom.add(progress, BorderLayout.NORTH);
        bottom.add(status, BorderLayout.SOUTH);

        setLayout(new BorderLayout());
        add(top, BorderLayout.NORTH);
        add(camera, BorderLayout.CENTER);
        add(bottom, BorderLayout.SOUTH);

        try {
            detector = new FaceDetector();
        } catch (IOException | LinkageError e) {
            startButton.setEnabled(false);
            status.setText("Face detector unavailable: " + e);
        }
        loadStudents();

        startButton.addActionListener(e -> startCapture());
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosed(WindowEvent e) {
                camera.stop();
            }
        });
    }

    private void loadStudents() {
        try {
            for (Student s : studentDAO.getAllStudents()) {
                studentBox.addItem(s);
            }
            if (studentBox.getItemCount() == 0) {
                startButton.setEnabled(false);
                status.setText("No students yet - register a student first.");
            }
        } catch (SQLException e) {
            startButton.setEnabled(false);
            status.setText("Database error: " + e.getMessage());
        }
    }

    private void startCapture() {
        Student student = (Student) studentBox.getSelectedItem();
        if (student == null) {
            return;
        }
        int existing = faceStore.count(student.getStudentId());
        if (existing > 0) {
            int choice = JOptionPane.showConfirmDialog(this,
                    student.getName() + " already has " + existing + " face samples.\nReplace them?",
                    "Re-enrol face", JOptionPane.YES_NO_OPTION);
            if (choice != JOptionPane.YES_OPTION) {
                return;
            }
        }
        try {
            faceStore.delete(student.getStudentId());
        } catch (IOException e) {
            status.setText("Could not clear old samples: " + e.getMessage());
            return;
        }
        target = student;
        captured.set(0);
        lastSaveAt = 0;
        progress.setValue(0);
        setControlsEnabled(false);
        status.setText("Look at the camera. Turn your head very slightly between samples.");
        camera.start(AppConfig.cameraIndex(), this::onFrame, message -> {
            status.setText(message);
            setControlsEnabled(true);
        });
    }

    /** Runs on the camera thread. */
    private List<CameraPanel.Overlay> onFrame(Mat frame) {
        List<FaceDetector.DetectedFace> faces = detector.detect(frame);
        List<CameraPanel.Overlay> overlays = new ArrayList<>();
        Color color = faces.size() == 1 ? Color.GREEN : Color.ORANGE;
        for (FaceDetector.DetectedFace f : faces) {
            overlays.add(new CameraPanel.Overlay(f.box(), "", color));
        }

        int count = captured.get();
        if (count >= SAMPLES) {
            return overlays;
        }
        if (faces.size() > 1) {
            setStatusLater("Only one person should be in front of the camera.");
        } else if (faces.size() == 1 && System.currentTimeMillis() - lastSaveAt >= INTERVAL_MS) {
            try {
                faceStore.save(target.getStudentId(), count, faces.get(0).face());
            } catch (IOException e) {
                SwingUtilities.invokeLater(() -> failCapture("Could not save image: " + e.getMessage()));
                return overlays;
            }
            lastSaveAt = System.currentTimeMillis();
            int now = captured.incrementAndGet();
            SwingUtilities.invokeLater(() -> {
                progress.setValue(now);
                progress.setString(now + " / " + SAMPLES);
            });
            if (now >= SAMPLES) {
                SwingUtilities.invokeLater(this::finishCapture);
            }
        } else if (faces.isEmpty()) {
            setStatusLater("No face found - face the camera in good light.");
        }
        return overlays;
    }

    private void setStatusLater(String text) {
        SwingUtilities.invokeLater(() -> status.setText(text));
    }

    private void finishCapture() {
        camera.stop();
        Student student = target;
        try {
            studentDAO.setFaceId(student.getStudentId(), student.getId());
            status.setText("Done - " + SAMPLES + " samples saved for " + student.getName() + ".");
            JOptionPane.showMessageDialog(this, "Face enrolled for " + student.getName() + ".");
        } catch (SQLException e) {
            status.setText("Images saved, but database update failed: " + e.getMessage());
        }
        setControlsEnabled(true);
    }

    private void failCapture(String message) {
        camera.stop();
        status.setText(message);
        setControlsEnabled(true);
    }

    private void setControlsEnabled(boolean enabled) {
        startButton.setEnabled(enabled && detector != null);
        studentBox.setEnabled(enabled);
    }
}
