package ui;

import config.AppConfig;
import dao.AttendanceDAO;
import dao.StudentDAO;
import model.Student;
import org.opencv.core.Mat;
import service.FaceDetector;
import service.FaceRecognitionService;
import service.FaceStore;

import javax.swing.BorderFactory;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSlider;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.IOException;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Live face recognition: recognised students are marked present automatically. */
public class AttendanceFrame extends JFrame {

    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("HH:mm:ss");

    private final StudentDAO studentDAO = new StudentDAO();
    private final AttendanceDAO attendanceDAO = new AttendanceDAO();
    private final FaceRecognitionService recognition =
            new FaceRecognitionService(new FaceStore(AppConfig.facesDir()));
    private FaceDetector detector;

    private final CameraPanel camera = new CameraPanel();
    private final JButton startButton = new JButton("Start camera");
    private final JButton stopButton = new JButton("Stop camera");
    private final JSlider thresholdSlider = new JSlider(20, 120,
            Math.max(20, Math.min(120, (int) Math.round(AppConfig.matchThreshold()))));
    private final JLabel thresholdLabel = new JLabel();
    private final JLabel status = new JLabel("Loading enrolled faces...");
    private final DefaultListModel<String> logModel = new DefaultListModel<>();
    private final JTextField manualField = new JTextField(10);

    private volatile double threshold = thresholdSlider.getValue();
    private volatile LocalDate sessionDate = LocalDate.now();
    private final int confirmFrames = AppConfig.confirmFrames();

    private final Map<Integer, Integer> streaks = new HashMap<>();          // camera thread only
    private final Set<Integer> handledToday = ConcurrentHashMap.newKeySet();
    private final ExecutorService dbExecutor = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "attendance-db");
        t.setDaemon(true);
        return t;
    });

    public AttendanceFrame() {
        setTitle("Take Attendance - Face Recognition");
        setSize(1050, 620);
        setLocationRelativeTo(null);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);

        JPanel side = new JPanel();
        side.setLayout(new BorderLayout(8, 8));
        side.setPreferredSize(new Dimension(320, 0));
        side.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        JPanel controls = new JPanel(new GridLayout(0, 1, 5, 5));
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEFT, 5, 0));
        buttons.add(startButton);
        buttons.add(stopButton);
        controls.add(buttons);
        controls.add(thresholdLabel);
        controls.add(thresholdSlider);
        JPanel manual = new JPanel(new FlowLayout(FlowLayout.LEFT, 5, 0));
        JButton manualButton = new JButton("Mark manually");
        manual.add(new JLabel("ID:"));
        manual.add(manualField);
        manual.add(manualButton);
        controls.add(manual);
        side.add(controls, BorderLayout.NORTH);

        JList<String> log = new JList<>(logModel);
        JScrollPane logScroll = new JScrollPane(log);
        logScroll.setBorder(BorderFactory.createTitledBorder("Activity"));
        side.add(logScroll, BorderLayout.CENTER);
        side.add(status, BorderLayout.SOUTH);

        setLayout(new BorderLayout());
        add(camera, BorderLayout.CENTER);
        add(side, BorderLayout.EAST);

        updateThresholdLabel();
        thresholdSlider.addChangeListener(e -> {
            threshold = thresholdSlider.getValue();
            updateThresholdLabel();
        });
        startButton.setEnabled(false);
        stopButton.setEnabled(false);
        startButton.addActionListener(e -> startCamera());
        stopButton.addActionListener(e -> stopCamera());
        manualButton.addActionListener(e -> markManually());

        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosed(WindowEvent e) {
                camera.stop();
                dbExecutor.shutdown();
            }
        });

        try {
            detector = new FaceDetector();
            loadModel();
        } catch (IOException | LinkageError e) {
            status.setText("Face detector unavailable: " + e);
        }
    }

    private void updateThresholdLabel() {
        thresholdLabel.setText("Match threshold: " + thresholdSlider.getValue() + "  (lower = stricter)");
    }

    /** Trains the LBPH model from the saved face images on a background thread. */
    private void loadModel() {
        new SwingWorker<Integer, Void>() {
            @Override
            protected Integer doInBackground() throws Exception {
                return recognition.train(studentDAO.getAllStudents());
            }

            @Override
            protected void done() {
                try {
                    int enrolled = get();
                    if (enrolled == 0) {
                        status.setText("No enrolled faces. Use 'Capture Face' first.");
                        JOptionPane.showMessageDialog(AttendanceFrame.this,
                                "No student has a captured face yet.\nUse 'Capture Face' from the dashboard first.");
                    } else {
                        status.setText(enrolled + " student(s) loaded.");
                        startButton.setEnabled(true);
                        startCamera();
                    }
                } catch (Exception e) {
                    status.setText("Could not load faces: " + e.getMessage());
                }
            }
        }.execute();
    }

    private void startCamera() {
        streaks.clear();
        startButton.setEnabled(false);
        stopButton.setEnabled(true);
        camera.start(AppConfig.cameraIndex(), this::onFrame, message -> {
            status.setText(message);
            startButton.setEnabled(true);
            stopButton.setEnabled(false);
        });
    }

    private void stopCamera() {
        camera.stop();
        startButton.setEnabled(true);
        stopButton.setEnabled(false);
    }

    /** Runs on the camera thread for every frame. */
    private List<CameraPanel.Overlay> onFrame(Mat frame) {
        LocalDate today = LocalDate.now();
        if (!today.equals(sessionDate)) {      // app left open past midnight: new day, new attendance
            sessionDate = today;
            handledToday.clear();
        }
        List<FaceDetector.DetectedFace> faces = detector.detect(frame);
        List<CameraPanel.Overlay> overlays = new ArrayList<>();
        Set<Integer> seen = new HashSet<>();

        for (FaceDetector.DetectedFace f : faces) {
            FaceRecognitionService.Match match = recognition.recognize(f.face(), threshold);
            if (!match.isKnown()) {
                overlays.add(new CameraPanel.Overlay(f.box(), "Unknown", Color.RED));
                continue;
            }
            Student s = match.student();
            seen.add(s.getId());
            int streak = streaks.merge(s.getId(), 1, Integer::sum);
            boolean done = handledToday.contains(s.getId());
            String label = s.getName() + (done ? "  (present)" : "");
            overlays.add(new CameraPanel.Overlay(f.box(), label, done ? Color.CYAN : Color.GREEN));

            if (streak >= confirmFrames && handledToday.add(s.getId())) {
                markAsync(s);
            }
        }
        streaks.keySet().retainAll(seen);   // a streak must be unbroken
        return overlays;
    }

    private void markAsync(Student s) {
        dbExecutor.submit(() -> {
            try {
                AttendanceDAO.MarkResult result = attendanceDAO.markAttendance(s.getStudentId());
                log(result == AttendanceDAO.MarkResult.MARKED
                        ? s.getName() + " marked PRESENT"
                        : s.getName() + " was already marked today");
            } catch (SQLException e) {
                handledToday.remove(s.getId());   // allow a retry
                log("Database error for " + s.getName() + ": " + e.getMessage());
            }
        });
    }

    private void markManually() {
        String id = manualField.getText().trim();
        if (id.isEmpty()) {
            return;
        }
        dbExecutor.submit(() -> {
            try {
                Student s = studentDAO.getByStudentId(id);
                if (s == null) {
                    log("Unknown student ID: " + id);
                    return;
                }
                AttendanceDAO.MarkResult result = attendanceDAO.markAttendance(id);
                handledToday.add(s.getId());
                log(result == AttendanceDAO.MarkResult.MARKED
                        ? s.getName() + " marked PRESENT (manual)"
                        : s.getName() + " was already marked today");
            } catch (SQLException e) {
                log("Database error: " + e.getMessage());
            }
        });
        manualField.setText("");
    }

    private void log(String message) {
        String line = LocalTime.now().format(TIME_FMT) + "  " + message;
        SwingUtilities.invokeLater(() -> {
            logModel.add(0, line);
            status.setText(message);
        });
    }
}
