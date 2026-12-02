package util;

/** Loads the OpenCV native library once (the org.openpnp:opencv jar bundles it for every OS). */
public final class OpenCvLoader {

    private static boolean loaded;

    private OpenCvLoader() {
    }

    public static synchronized void load() {
        if (!loaded) {
            nu.pattern.OpenCV.loadLocally();
            loaded = true;
        }
    }
}
