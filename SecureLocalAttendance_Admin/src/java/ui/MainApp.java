package attendance.ui;

import attendance.service.ApiServer;
import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;

public class MainApp extends Application {
    private static Stage primaryStage;
    private static String currentUserId;
    private static ApiServer apiServer;

    public static String getCurrentUserId() {
        return currentUserId;
    }

    public static void setCurrentUserId(String userId) {
        currentUserId = userId;
    }

    @Override
    public void start(Stage stage) throws Exception {
        primaryStage = stage;

        // Start the central API server for connections
        try {
            apiServer = new ApiServer();
            apiServer.start();
            System.out.println(
                    "ADMIN SERVER MODE: Running at http://" + ApiServer.getLocalIp() + ":" + ApiServer.getPort());
        } catch (Exception e) {
            System.err.println("Failed to start central API server: " + e.getMessage());
        }

        FXMLLoader loader = new FXMLLoader(getClass().getResource("/fxml/login.fxml"));
        Parent root = loader.load();
        Scene scene = new Scene(root, 1200, 800);
        scene.getStylesheets().add(getClass().getResource("/css/style.css").toExternalForm());
        primaryStage.setTitle("ENSCS Central Admin Portal");
        primaryStage.setScene(scene);
        primaryStage.show();

        primaryStage.setOnCloseRequest(e -> {
            if (apiServer != null)
                apiServer.stop();
        });
    }

    public static void setRoot(String fxml) throws Exception {
        FXMLLoader loader = new FXMLLoader(MainApp.class.getResource("/fxml/" + fxml + ".fxml"));
        Parent root = loader.load();
        Scene scene = new Scene(root, 1200, 800);
        scene.getStylesheets().add(MainApp.class.getResource("/css/style.css").toExternalForm());
        primaryStage.setScene(scene);
    }

    public static String getServerUrl() {
        return "http://" + ApiServer.getLocalIp() + ":" + ApiServer.getPort();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
