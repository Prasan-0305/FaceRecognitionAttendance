package model;

import java.time.LocalDate;
import java.time.LocalTime;

/** One row of the attendance report. */
public record Attendance(
        String studentId,
        String studentName,
        String department,
        LocalDate date,
        LocalTime time,
        String status) {
}
