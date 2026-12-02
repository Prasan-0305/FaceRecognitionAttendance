package ui;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import java.awt.BorderLayout;
import java.awt.Font;
import java.awt.GridLayout;

public class DashboardFrame extends JFrame {

    public DashboardFrame() {
        setTitle("Face Recognition Attendance System");
        setSize(800, 500);
        setLocationRelativeTo(null);
        setDefaultCloseOperation(EXIT_ON_CLOSE);

        JLabel heading = new JLabel("Dashboard", JLabel.CENTER);
        heading.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 24));
        heading.setBorder(BorderFactory.createEmptyBorder(20, 0, 0, 0));

        JPanel grid = new JPanel(new GridLayout(2, 2, 20, 20));
        grid.setBorder(BorderFactory.createEmptyBorder(30, 40, 40, 40));

        JButton registerButton = bigButton("1. Register Student");
        JButton captureButton = bigButton("2. Capture Face");
        JButton attendanceButton = bigButton("3. Take Attendance (Camera)");
        JButton reportButton = bigButton("4. Attendance Report");

        grid.add(registerButton);
        grid.add(captureButton);
        grid.add(attendanceButton);
        grid.add(reportButton);

        setLayout(new BorderLayout());
        add(heading, BorderLayout.NORTH);
        add(grid, BorderLayout.CENTER);

        registerButton.addActionListener(e -> new StudentRegistrationFrame().setVisible(true));
        captureButton.addActionListener(e -> new FaceCaptureFrame().setVisible(true));
        attendanceButton.addActionListener(e -> new AttendanceFrame().setVisible(true));
        reportButton.addActionListener(e -> new ReportFrame().setVisible(true));
    }

    private static JButton bigButton(String text) {
        JButton b = new JButton(text);
        b.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 18));
        return b;
    }
}
