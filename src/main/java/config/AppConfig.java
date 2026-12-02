package config;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Properties;

/**
 * Central configuration. Order of precedence:
 * environment variable  >  config.properties in the working directory  >  built-in default.
 */
public final class AppConfig {

    private static final Properties FILE = loadFile();

    private AppConfig() {
    }

    private static Properties loadFile() {
        Properties props = new Properties();
        Path path = Paths.get("config.properties");
        if (Files.isRegularFile(path)) {
            try (InputStream in = Files.newInputStream(path)) {
                props.load(in);
            } catch (IOException e) {
                System.err.println("Could not read config.properties: " + e.getMessage());
            }
        }
        return props;
    }

    private static String get(String envKey, String propKey, String defaultValue) {
        String env = System.getenv(envKey);
        if (env != null && !env.isBlank()) {
            return env.trim();
        }
        return FILE.getProperty(propKey, defaultValue).trim();
    }

    private static int getInt(String envKey, String propKey, int defaultValue) {
        try {
            return Integer.parseInt(get(envKey, propKey, String.valueOf(defaultValue)));
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }

    private static double getDouble(String envKey, String propKey, double defaultValue) {
        try {
            return Double.parseDouble(get(envKey, propKey, String.valueOf(defaultValue)));
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }

    public static String dbUrl() {
        return get("DB_URL", "db.url",
                "jdbc:mysql://localhost:3306/face_attendance"
                        + "?createDatabaseIfNotExist=true&useSSL=false"
                        + "&allowPublicKeyRetrieval=true");
    }

    public static String dbUser() {
        return get("DB_USER", "db.user", "root");
    }

    public static String dbPassword() {
        return get("DB_PASSWORD", "db.password", "");
    }

    public static Path facesDir() {
        return Paths.get(get("FACES_DIR", "faces.dir", "faces"));
    }

    public static int cameraIndex() {
        return getInt("CAMERA_INDEX", "camera.index", 0);
    }

    /** LBPH chi-square distance below which a face counts as a match (lower = stricter). */
    public static double matchThreshold() {
        return getDouble("MATCH_THRESHOLD", "match.threshold", 70.0);
    }

    /** Consecutive frames a face must be recognised before attendance is written. */
    public static int confirmFrames() {
        return Math.max(1, getInt("CONFIRM_FRAMES", "confirm.frames", 4));
    }
}
