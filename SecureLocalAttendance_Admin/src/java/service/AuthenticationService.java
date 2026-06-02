package attendance.service;

import attendance.data.DatabaseManager;
import org.mindrot.jbcrypt.BCrypt;

public class AuthenticationService {

    public static class AuthResult {
        public boolean success;
        public String role;
        public String message;

        public AuthResult(boolean success, String role, String message) {
            this.success = success;
            this.role = role;
            this.message = message;
        }
    }

    private static final String DEFAULT_PASSWORD = "changeme";

    public static AuthResult login(String userId, String password) {
        // First check if user exists in our CSVs
        String role = null;
        if (DatabaseManager.validateId(userId, DatabaseManager.ADMIN_CSV)) {
            role = "admin";
        } else if (DatabaseManager.getStudentById(userId, DatabaseManager.STUDENTS_CSV) != null) {
            role = "student_dashboard";
        }

        if (role == null) {
            return new AuthResult(false, null, "User ID not found.");
        }

        // Verify password using BCrypt
        String storedHash = DatabaseManager.getPasswordHash(userId);

        if (storedHash == null || storedHash.isEmpty()) {
            // First-time login: hash the default password and store it
            String hashedDefault = BCrypt.hashpw(DEFAULT_PASSWORD, BCrypt.gensalt());
            DatabaseManager.savePasswordHash(userId, hashedDefault);
            storedHash = hashedDefault;
        }

        if (BCrypt.checkpw(password, storedHash)) {
            return new AuthResult(true, role, "Login successful");
        } else {
            return new AuthResult(false, null, "Invalid password.");
        }
    }

    /**
     * Hashes a plaintext password using BCrypt.
     * Use this when registering users or changing passwords.
     */
    public static String hashPassword(String plaintext) {
        return BCrypt.hashpw(plaintext, BCrypt.gensalt());
    }
}
