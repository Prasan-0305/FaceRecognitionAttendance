package model;

import java.util.regex.Pattern;

public class Student {

    private static final Pattern ID_PATTERN = Pattern.compile("[A-Za-z0-9_-]{1,30}");

    private int id;
    private String studentId;
    private String name;
    private String department;
    private int year;
    private String email;
    private int faceId;

    public Student() {
    }

    public Student(String studentId, String name, String department, int year, String email) {
        this.studentId = studentId;
        this.name = name;
        this.department = department;
        this.year = year;
        this.email = email;
    }

    /** IDs become folder names for face images, so only letters, digits, '_' and '-' are allowed. */
    public static boolean isValidStudentId(String value) {
        return value != null && ID_PATTERN.matcher(value).matches();
    }

    public int getId() { return id; }
    public String getStudentId() { return studentId; }
    public String getName() { return name; }
    public String getDepartment() { return department; }
    public int getYear() { return year; }
    public String getEmail() { return email; }
    public int getFaceId() { return faceId; }

    public void setId(int id) { this.id = id; }
    public void setStudentId(String studentId) { this.studentId = studentId; }
    public void setName(String name) { this.name = name; }
    public void setDepartment(String department) { this.department = department; }
    public void setYear(int year) { this.year = year; }
    public void setEmail(String email) { this.email = email; }
    public void setFaceId(int faceId) { this.faceId = faceId; }

    public boolean hasFace() {
        return faceId > 0;
    }

    @Override
    public String toString() {
        return studentId + " - " + name;
    }
}
