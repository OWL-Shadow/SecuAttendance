package attendance.exception;

public class NetworkSpoofingException extends Exception {
    public NetworkSpoofingException(String message) {
        super(message);
    }

    public NetworkSpoofingException(String message, Throwable cause) {
        super(message, cause);
    }
}
