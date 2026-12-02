package ui;

import dao.AttendanceDAO;
import model.Attendance;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.io.File;
import java.io.IOException;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;

public class ReportFrame extends JFrame {

    private final AttendanceDAO dao = new AttendanceDAO();
    private final JTextField fromField = new JTextField(LocalDate.now().toString(), 9);
    private final JTextField toField = new JTextField(LocalDate.now().toString(), 9);
    private final JTextField studentField = new JTextField(9);
    private final JLabel summary = new JLabel(" ");
    private final DefaultTableModel model = new DefaultTableModel(
            new Object[]{"Student ID", "Name", "Department", "Date", "Time", "Status"}, 0) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };
    private final JTable table = new JTable(model);
    private List<Attendance> lastResult = new ArrayList<>();

    public ReportFrame() {
        setTitle("Attendance Report");
        setSize(900, 560);
        setLocationRelativeTo(null);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);

        JPanel filters = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 8));
        filters.add(new JLabel("From (yyyy-mm-dd):"));
        filters.add(fromField);
        filters.add(new JLabel("To:"));
        filters.add(toField);
        filters.add(new JLabel("Student ID contains:"));
        filters.add(studentField);
        JButton search = new JButton("Search");
        JButton export = new JButton("Export CSV");
        filters.add(search);
        filters.add(export);

        JPanel bottom = new JPanel(new BorderLayout());
        bottom.setBorder(BorderFactory.createEmptyBorder(4, 10, 6, 10));
        bottom.add(summary, BorderLayout.WEST);

        setLayout(new BorderLayout());
        add(filters, BorderLayout.NORTH);
        add(new JScrollPane(table), BorderLayout.CENTER);
        add(bottom, BorderLayout.SOUTH);

        search.addActionListener(e -> load());
        export.addActionListener(e -> exportCsv());
        load();
    }

    private void load() {
        LocalDate from;
        LocalDate to;
        try {
            from = LocalDate.parse(fromField.getText().trim());
            to = LocalDate.parse(toField.getText().trim());
        } catch (DateTimeParseException e) {
            JOptionPane.showMessageDialog(this, "Dates must look like 2026-09-19.",
                    "Check your input", JOptionPane.WARNING_MESSAGE);
            return;
        }
        try {
            lastResult = dao.getReport(from, to, studentField.getText());
            model.setRowCount(0);
            for (Attendance a : lastResult) {
                model.addRow(new Object[]{a.studentId(), a.studentName(), a.department(),
                        a.date(), a.time(), a.status()});
            }
            summary.setText(lastResult.size() + " record(s) from " + from + " to " + to);
        } catch (SQLException e) {
            JOptionPane.showMessageDialog(this, "Database error: " + e.getMessage(),
                    "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void exportCsv() {
        if (lastResult.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Nothing to export - run a search first.");
            return;
        }
        JFileChooser chooser = new JFileChooser();
        chooser.setSelectedFile(new File("attendance_report.csv"));
        if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) {
            return;
        }
        try (Writer w = Files.newBufferedWriter(chooser.getSelectedFile().toPath(), StandardCharsets.UTF_8)) {
            w.write('\uFEFF');   // BOM so Excel reads UTF-8 names correctly
            w.write("Student ID,Name,Department,Date,Time,Status\n");
            for (Attendance a : lastResult) {
                w.write(String.join(",",
                        csv(a.studentId()), csv(a.studentName()), csv(a.department()),
                        a.date().toString(), a.time().toString(), csv(a.status())));
                w.write('\n');
            }
            JOptionPane.showMessageDialog(this, "Saved to " + chooser.getSelectedFile());
        } catch (IOException e) {
            JOptionPane.showMessageDialog(this, "Could not save file: " + e.getMessage(),
                    "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    /** Quotes a CSV cell and neutralises spreadsheet formula injection. */
    private static String csv(String value) {
        if (value == null) {
            return "";
        }
        String v = value;
        if (!v.isEmpty() && "=+-@".indexOf(v.charAt(0)) >= 0) {
            v = "'" + v;
        }
        return "\"" + v.replace("\"", "\"\"") + "\"";
    }
}
