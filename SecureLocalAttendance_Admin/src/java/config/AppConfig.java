package attendance.config;

import java.io.FileInputStream;
import java.io.IOException;
import java.util.Properties;

public class AppConfig {
    public enum Mode {
        ADMIN, STUDENT
    }

    private static Mode mode = Mode.ADMIN; // Default
    private static String serverUrl = "http://localhost:7777";

    private static final String CONFIG_FILE = "config.properties";

    static {
        loadFromFile();
    }

    private static void loadFromFile() {
        Properties props = new Properties();
        try (FileInputStream fis = new FileInputStream(CONFIG_FILE)) {
            props.load(fis);
            String url = props.getProperty("server.url");
            if (url != null && !url.isEmpty()) {
                serverUrl = url;
            }
        } catch (IOException e) {
            // Config file not found — use defaults, which is fine for local development
        }
    }

    public static Mode getMode() {
        return mode;
    }

    public static void setMode(Mode mode) {
        AppConfig.mode = mode;
    }

    public static String getServerUrl() {
        return serverUrl;
    }

    public static void setServerUrl(String serverUrl) {
        AppConfig.serverUrl = serverUrl;
    }

    public static boolean isStudentMode() {
        return mode == Mode.STUDENT;
    }

    public static boolean isAdminMode() {
        return mode == Mode.ADMIN;
    }
}
