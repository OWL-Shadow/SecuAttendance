package attendance.ui;

import attendance.config.AppConfig;

public class StudentApp {
    public static void main(String[] args) {
        AppConfig.setMode(AppConfig.Mode.STUDENT);
        MainApp.main(args);
    }
}
