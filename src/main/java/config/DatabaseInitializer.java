package config;

import dao.UserDAO;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;

/** Creates the tables (and a default admin) on first run, so no manual SQL is required. */
public final class DatabaseInitializer {

    private DatabaseInitializer() {
    }

    public static void init() throws SQLException {
        try (Connection connection = DatabaseConnection.getConnection();
             Statement st = connection.createStatement()) {

            st.executeUpdate("""
                    CREATE TABLE IF NOT EXISTS users (
                        id INT PRIMARY KEY AUTO_INCREMENT,
                        username VARCHAR(50) UNIQUE NOT NULL,
                        password VARCHAR(255) NOT NULL
                    )""");

            st.executeUpdate("""
                    CREATE TABLE IF NOT EXISTS students (
                        id INT PRIMARY KEY AUTO_INCREMENT,
                        student_id VARCHAR(30) UNIQUE NOT NULL,
                        name VARCHAR(100) NOT NULL,
                        department VARCHAR(100),
                        `year` INT,
                        email VARCHAR(100),
                        face_id INT NOT NULL DEFAULT 0
                    )""");

            st.executeUpdate("""
                    CREATE TABLE IF NOT EXISTS attendance (
                        id INT PRIMARY KEY AUTO_INCREMENT,
                        student_id VARCHAR(30) NOT NULL,
                        attendance_date DATE NOT NULL,
                        attendance_time TIME NOT NULL,
                        status VARCHAR(20) NOT NULL DEFAULT 'Present',
                        UNIQUE KEY uq_student_day (student_id, attendance_date),
                        CONSTRAINT fk_attendance_student FOREIGN KEY (student_id)
                            REFERENCES students(student_id)
                            ON DELETE CASCADE ON UPDATE CASCADE
                    )""");
        }
        new UserDAO().createDefaultAdminIfMissing();
    }
}
