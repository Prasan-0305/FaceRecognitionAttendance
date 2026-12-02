package dao;

import config.DatabaseConnection;
import model.Attendance;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

public class AttendanceDAO {

    public enum MarkResult { MARKED, ALREADY_MARKED }

    private static final int MYSQL_DUPLICATE_ENTRY = 1062;

    /** Marks the student present for today (server date/time). One row per student per day. */
    public MarkResult markAttendance(String studentId) throws SQLException {
        String sql = "INSERT INTO attendance (student_id, attendance_date, attendance_time, status) "
                + "VALUES (?, CURDATE(), CURTIME(), 'Present')";
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, studentId);
            ps.executeUpdate();
            return MarkResult.MARKED;
        } catch (SQLException e) {
            if (e.getErrorCode() == MYSQL_DUPLICATE_ENTRY) {
                return MarkResult.ALREADY_MARKED;
            }
            throw e;
        }
    }

    /** @param studentIdFilter optional substring of the student ID; null/blank = everyone. */
    public List<Attendance> getReport(LocalDate from, LocalDate to, String studentIdFilter)
            throws SQLException {
        StringBuilder sql = new StringBuilder("""
                SELECT a.student_id, s.name, s.department,
                       a.attendance_date, a.attendance_time, a.status
                FROM attendance a
                JOIN students s ON a.student_id = s.student_id
                WHERE a.attendance_date BETWEEN ? AND ?
                """);
        boolean filter = studentIdFilter != null && !studentIdFilter.isBlank();
        if (filter) {
            sql.append(" AND a.student_id LIKE ?");
        }
        sql.append(" ORDER BY a.attendance_date DESC, a.attendance_time DESC");

        List<Attendance> rows = new ArrayList<>();
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement ps = connection.prepareStatement(sql.toString())) {
            ps.setObject(1, from);
            ps.setObject(2, to);
            if (filter) {
                ps.setString(3, "%" + studentIdFilter.trim() + "%");
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    rows.add(new Attendance(
                            rs.getString("student_id"),
                            rs.getString("name"),
                            rs.getString("department"),
                            rs.getObject("attendance_date", LocalDate.class),
                            rs.getObject("attendance_time", LocalTime.class),
                            rs.getString("status")));
                }
            }
        }
        return rows;
    }
}
