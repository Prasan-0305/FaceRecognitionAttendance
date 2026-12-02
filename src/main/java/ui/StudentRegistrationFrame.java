package ui;

import config.AppConfig;
import dao.StudentDAO;
import model.Student;
import service.FaceStore;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.GridLayout;
import java.io.IOException;
import java.sql.SQLException;
import java.util.List;

public class StudentRegistrationFrame extends JFrame {

    private final StudentDAO dao = new StudentDAO();
    private final FaceStore faceStore = new FaceStore(AppConfig.facesDir());

    private final JTextField studentIdField = new JTextField();
    private final JTextField nameField = new JTextField();
    private final JTextField departmentField = new JTextField();
    private final JTextField yearField = new JTextField();
    private final JTextField emailField = new JTextField();

    private final DefaultTableModel tableModel = new DefaultTableModel(
            new Object[]{"Student ID", "Name", "Department", "Year", "Email", "Face enrolled"}, 0) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };
    private final JTable table = new JTable(tableModel);

    public StudentRegistrationFrame() {
        setTitle("Student Registration");
        setSize(820, 600);
        setLocationRelativeTo(null);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);

        JPanel form = new JPanel(new GridLayout(6, 2, 10, 10));
        form.setBorder(BorderFactory.createEmptyBorder(20, 30, 10, 30));
        form.add(new JLabel("Student ID (letters, digits, _ -)"));
        form.add(studentIdField);
        form.add(new JLabel("Name"));
        form.add(nameField);
        form.add(new JLabel("Department"));
        form.add(departmentField);
        form.add(new JLabel("Year"));
        form.add(yearField);
        form.add(new JLabel("Email"));
        form.add(emailField);
        JButton registerButton = new JButton("Register");
        JButton deleteButton = new JButton("Delete selected student");
        form.add(deleteButton);
        form.add(registerButton);

        setLayout(new BorderLayout());
        add(form, BorderLayout.NORTH);
        add(new JScrollPane(table), BorderLayout.CENTER);

        registerButton.addActionListener(e -> register());
        deleteButton.addActionListener(e -> deleteSelected());
        refresh();
    }

    private void register() {
        String studentId = studentIdField.getText().trim();
        String name = nameField.getText().trim();
        if (!Student.isValidStudentId(studentId)) {
            warn("Student ID must be 1-30 characters: letters, digits, '_' or '-'.");
            return;
        }
        if (name.isEmpty()) {
            warn("Name is required.");
            return;
        }
        int year;
        try {
            year = Integer.parseInt(yearField.getText().trim());
        } catch (NumberFormatException e) {
            warn("Year must be a number.");
            return;
        }
        Student student = new Student(studentId, name, departmentField.getText().trim(),
                year, emailField.getText().trim());
        try {
            dao.addStudent(student);
            JOptionPane.showMessageDialog(this,
                    "Student registered. Next step: 'Capture Face' from the dashboard.");
            studentIdField.setText("");
            nameField.setText("");
            departmentField.setText("");
            yearField.setText("");
            emailField.setText("");
            refresh();
        } catch (SQLException e) {
            if (StudentDAO.isDuplicateError(e)) {
                warn("A student with ID '" + studentId + "' already exists.");
            } else {
                JOptionPane.showMessageDialog(this, "Database error: " + e.getMessage(),
                        "Error", JOptionPane.ERROR_MESSAGE);
            }
        }
    }

    private void deleteSelected() {
        int row = table.getSelectedRow();
        if (row < 0) {
            warn("Select a student in the table first.");
            return;
        }
        String studentId = (String) tableModel.getValueAt(row, 0);
        int choice = JOptionPane.showConfirmDialog(this,
                "Delete " + studentId + ", their face images AND their attendance history?",
                "Confirm delete", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
        if (choice != JOptionPane.YES_OPTION) {
            return;
        }
        try {
            dao.deleteByStudentId(studentId);
            faceStore.delete(studentId);
            refresh();
        } catch (SQLException | IOException e) {
            JOptionPane.showMessageDialog(this, "Could not delete: " + e.getMessage(),
                    "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void refresh() {
        tableModel.setRowCount(0);
        try {
            List<Student> students = dao.getAllStudents();
            for (Student s : students) {
                tableModel.addRow(new Object[]{s.getStudentId(), s.getName(), s.getDepartment(),
                        s.getYear(), s.getEmail(), s.hasFace() ? "Yes" : "No"});
            }
        } catch (SQLException e) {
            JOptionPane.showMessageDialog(this, "Could not load students: " + e.getMessage(),
                    "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void warn(String message) {
        JOptionPane.showMessageDialog(this, message, "Check your input", JOptionPane.WARNING_MESSAGE);
    }
}
