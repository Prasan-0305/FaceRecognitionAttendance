<<<<<<< HEAD
# Face Recognition Attendance (Java Swing + OpenCV + MySQL)

Register students, capture their faces from a webcam, and mark attendance automatically
when the camera recognises them. Reports can be filtered by date/student and exported to CSV.

## Requirements
* JDK 17 or newer, Maven 3.8+
* MySQL 8 (running locally)
* A webcam

## Run it
1. Copy `config.properties.example` to `config.properties` and put your MySQL password in it
   (or set the `DB_PASSWORD` environment variable).
2. Build and start:
   ```
   mvn package
   java -jar target/face-attendance.jar        # or ./run.sh  /  run.bat
   ```
   Tables and a default admin are created automatically on first start (no manual SQL needed;
   `schema.sql` is only there for reference).
3. Log in with **admin / admin123** (change it - see below).

## Workflow
1. **Register Student** - ID, name, department, year, email.
2. **Capture Face** - pick the student and press Start. 30 samples are taken automatically
   (one face only in view; turn your head very slightly between samples; use good, even light).
3. **Take Attendance** - the camera opens, known faces get a green box + name, and after
   `confirm.frames` consecutive recognitions the student is marked Present (once per day).
   Unknown faces show a red box. The threshold slider tunes strictness; "Mark manually" is a fallback.
4. **Attendance Report** - filter and export CSV.

## How recognition works
* Face detection: OpenCV Haar cascade (`haarcascade_frontalface_default.xml`, bundled).
* Recognition: LBPH (Local Binary Patterns Histograms), implemented in pure Java in
  `service/LbphRecognizer.java`. It follows OpenCV's `LBPHFaceRecognizer` step by step
  (checked against OpenCV: identical labels and distances to 1e-6). It is written in Java because the
  OpenCV Java package on Maven does not include the `opencv_contrib` face module.
* Face crops are stored as 100x100 PNGs in `faces/<studentId>/`. The model is retrained from these
  images each time you open the attendance screen.
* Match distance is a chi-square score: **lower = more similar**. Default threshold is 70.
  If strangers get matched, lower it; if enrolled people show as "Unknown", raise it a little or re-capture in
  the lighting you will actually use. Tune it with the slider, then put the value in `config.properties`.

## Things you should know
* **Not spoof-proof.** LBPH + Haar can be fooled by a photo of a person. Do not use this as a
  security control; it is fine for classroom-style attendance.
* Accuracy depends on lighting and pose. Enrol in the same conditions you will use for attendance.
* Face images are biometric data - keep the `faces/` folder and the database protected and get consent
  from the people enrolled.
* The default admin password should be changed. Passwords are stored as salted PBKDF2 hashes;
  to set a new one, generate a hash with `util.PasswordUtil.hash(...)` and update the `users` table.

## Sanity check (no camera or database needed)
```
java -cp target/classes:target/test-classes SelfCheck
```

## Project layout
```
src/main/java
  Main.java                    entry point
  config/   AppConfig, DatabaseConnection, DatabaseInitializer
  model/    Student, Attendance, GrayImage
  dao/      UserDAO, StudentDAO, AttendanceDAO
  service/  FaceDetector (OpenCV), LbphRecognizer (pure Java), FaceRecognitionService, FaceStore
  ui/       LoginFrame, DashboardFrame, StudentRegistrationFrame, FaceCaptureFrame,
            AttendanceFrame, ReportFrame, CameraPanel
  util/     PasswordUtil, MatUtil, OpenCvLoader
src/main/resources/haarcascade_frontalface_default.xml
```

## Configuration (config.properties or environment variables)
| Setting | Env var | Default |
|---|---|---|
| db.url | DB_URL | jdbc:mysql://localhost:3306/face_attendance?... |
| db.user / db.password | DB_USER / DB_PASSWORD | root / (empty) |
| faces.dir | FACES_DIR | faces |
| camera.index | CAMERA_INDEX | 0 |
| match.threshold | MATCH_THRESHOLD | 70 |
| confirm.frames | CONFIRM_FRAMES | 4 |
=======
# FaceRecognitionAttendance
give this in 350 character Developed a Face Recognition-Based Attendance Management System using Java, Swing, OpenCV, and MySQL. Implemented Haar Cascade for face detection and LBPH for recognition. Features include student registration, webcam-based face capture, automatic attendance marking, admin login, attendance reports, and CSV export.
>>>>>>> 6de43f5b83c2d039dd9e3823d1ef7723932b9bbe
