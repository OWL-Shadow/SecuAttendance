package attendance.ui;

import attendance.config.AppConfig;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.TextInputDialog;
import javafx.stage.Stage;
import java.util.Optional;

public class MainApp extends Application {
    private static Stage primaryStage;
    private static String currentUserId;

    public static String getCurrentUserId() { return currentUserId; }
    public static void setCurrentUserId(String userId) { currentUserId = userId; }

    @Override
    public void start(Stage stage) throws Exception {
        primaryStage = stage;

        // Student mode: Ask for Admin IP
        TextInputDialog dialog = new TextInputDialog("127.0.0.1");
        dialog.setTitle("Connect to Admin Laptop");
        dialog.setHeaderText("Student Mode: Enter Admin Laptop IP Address");
        dialog.setContentText("IP Address:");
        Optional<String> result = dialog.showAndWait();
        if (result.isPresent()) {
            AppConfig.setServerUrl("http://" + result.get() + ":7777");
            System.out.println("STUDENT MODE: Connecting to " + AppConfig.getServerUrl());
        } else {
            Platform.exit();
            return;
        }

        FXMLLoader loader = new FXMLLoader(getClass().getResource("/fxml/login.fxml"));
        Parent root = loader.load();
        Scene scene = new Scene(root, 1200, 800);
        scene.getStylesheets().add(getClass().getResource("/css/style.css").toExternalForm());
        primaryStage.setTitle("ENSCS Cyber Check-In");
        primaryStage.setScene(scene);
        primaryStage.show();
    }

    public static void setRoot(String fxml) throws Exception {
        FXMLLoader loader = new FXMLLoader(MainApp.class.getResource("/fxml/" + fxml + ".fxml"));
        Parent root = loader.load();
        Scene scene = new Scene(root, 1200, 800);
        scene.getStylesheets().add(MainApp.class.getResource("/css/style.css").toExternalForm());
        primaryStage.setScene(scene);
    }

    public static String getServerUrl() {
        return AppConfig.getServerUrl();
    }

    public static void main(String[] args) { launch(args); }
}
