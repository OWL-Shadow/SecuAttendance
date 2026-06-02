package attendance;

import attendance.exception.SessionExpiredException;
import java.time.LocalDate;
import java.time.LocalTime;

public class AttendanceSession {
    private String courseId;
    private LocalDate sessionDate;
    private LocalTime startTime;
    private LocalTime endTime;

    // Kiosk is only operational between these hours
    private static final LocalTime OPERATIONAL_START = LocalTime.of(7, 0);
    private static final LocalTime OPERATIONAL_END   = LocalTime.of(20, 0);

    /**
     * Global check to see if the kiosk system should be active at this time.
     * Throws SessionExpiredException if called outside of allowed hours.
     */
    public static void assertSessionActive() throws SessionExpiredException {
        LocalTime now = LocalTime.now();

        if (now.isBefore(OPERATIONAL_START) || now.isAfter(OPERATIONAL_END)) {
            throw new SessionExpiredException(
                "System is outside operational hours (" +
                OPERATIONAL_START + "–" + OPERATIONAL_END + ").");
        }
    }

    public AttendanceSession(String courseId, LocalDate sessionDate, LocalTime startTime, LocalTime endTime) {
        this.courseId = courseId;
        this.sessionDate = sessionDate;
        this.startTime = startTime;
        this.endTime = endTime;
    }
    
    public String getCourseId() {
        return courseId;
    }
    
    public LocalDate getSessionDate() {
        return sessionDate;
    }
}
