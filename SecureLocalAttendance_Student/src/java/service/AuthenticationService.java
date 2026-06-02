package attendance.service;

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
}
