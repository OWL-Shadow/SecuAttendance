package attendance.ui;

import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.control.PasswordField;
import attendance.service.AuthenticationService;

public class LoginController {

    @FXML
    private TextField userIdField;
    
    @FXML
    private PasswordField passwordField;

    @FXML
    private Label errorLabel;

    @FXML
    public void handleLogin() {
        String userId = userIdField.getText() != null ? userIdField.getText().trim() : "";
        String password = passwordField.getText() != null ? passwordField.getText().trim() : "";

        if (userId.isEmpty() || password.isEmpty()) {
            errorLabel.setText("System Fault: ID and Password are required.");
            return;
        }

        try {
            AuthenticationService.AuthResult result = AuthenticationService.login(userId, password);

            if (result.success) {
                if ("student_dashboard".equals(result.role)) {
                    errorLabel.setText("Denied: Students must log in via Student Client.");
                    return;
                }
                MainApp.setCurrentUserId(userId);
                MainApp.setRoot(result.role);
            } else {
                errorLabel.setText(result.message);
            }
        } catch (Exception e) {
            e.printStackTrace();
            errorLabel.setText(" Fatal Error ");
        }
    }
}
