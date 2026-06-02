package attendance;

import java.io.Serializable;
import java.time.LocalTime;

public class AttendanceRecord implements Serializable {
    private static final long serialVersionUID = 1L;

    private String studentId;
    private LocalTime timeIn;
    private double matchScore;
    private String ipAddress;
    private String status;

    public AttendanceRecord(String studentId, LocalTime timeIn, double matchScore, String ipAddress, String status) {
        this.studentId = studentId;
        this.timeIn = timeIn;
        this.matchScore = matchScore;
        this.ipAddress = ipAddress;
        this.status = status;
    }

    public String getStudentId() {
        return studentId;
    }

    public LocalTime getTimeIn() {
        return timeIn;
    }

    public double getMatchScore() {
        return matchScore;
    }

    public String getIpAddress() {
        return ipAddress;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }
}
