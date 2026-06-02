package attendance;

import attendance.exception.SessionExpiredException;
import attendance.model.Student;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Collection;
import java.util.HashMap;

public class AttendanceSession {
    private String courseId;
    private LocalDate sessionDate;
    private LocalTime startTime;
    private LocalTime endTime;

    private HashMap<String, AttendanceRecord> records;

    // Kiosk is only operational between these hours
    private static final LocalTime OPERATIONAL_START = LocalTime.of(7, 0);
    private static final LocalTime OPERATIONAL_END   = LocalTime.of(20, 0);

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
        this.records = new HashMap<>();
    }

    public void recordAttendance(Student student, double matchScore, String ipAddress) throws SessionExpiredException {
        LocalTime now = LocalTime.now();

        if (now.isBefore(startTime) || now.isAfter(endTime)) {
            throw new SessionExpiredException("Attendance window is closed.");
        }

        if (records.containsKey(student.getId())) {
            // Student already checked
            return;
        }

        AttendanceRecord record = new AttendanceRecord(
                student.getId(),
                now,
                matchScore,
                ipAddress,
                "PRESENT");

        records.put(student.getId(), record);

        // Store attendance
        attendance.data.DatabaseManager.logAttendance(
                student.getId(),
                this.sessionDate.toString(),
                now.toString(),
                this.courseId,
                "PRESENT");
    }

    public boolean hasCheckedIn(String studentId) {
        return records.containsKey(studentId);
    }

    public Collection<AttendanceRecord> getAllRecords() {
        return records.values();
    }

    public String getCourseId() {
        return courseId;
    }

    public LocalDate getSessionDate() {
        return sessionDate;
    }
}
