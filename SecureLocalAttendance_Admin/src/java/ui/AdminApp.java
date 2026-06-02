package attendance.ui;

import attendance.config.AppConfig;

public class AdminApp {
    public static void main(String[] args) {
        AppConfig.setMode(AppConfig.Mode.ADMIN);
        MainApp.main(args);
    }
}
