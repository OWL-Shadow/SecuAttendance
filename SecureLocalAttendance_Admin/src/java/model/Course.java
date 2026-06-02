package attendance.model;

import java.io.Serializable;
import java.util.HashMap;
import java.util.Map;

public class Course implements Identifiable, Serializable {
    private static final long serialVersionUID = 1L;

    private String courseCode;
    private String courseName;
    private String instructorName;
    private String rawSchedule;
    private String room;
    private String targetGroup;
    private Map<String, String> schedule;

    public Course(String courseCode, String courseName, String instructorName, String rawSchedule, String room, String targetGroup) {
        this.courseCode = courseCode;
        this.courseName = courseName;
        this.instructorName = instructorName;
        this.rawSchedule = rawSchedule;
        this.room = room;
        this.targetGroup = targetGroup;
        this.schedule = new HashMap<>();
    }

    @Override
    public String getId() {
        return courseCode;
    }

    public String getCourseCode() {
        return courseCode;
    }

    public String getCourseName() {
        return courseName;
    }

    public void setCourseName(String courseName) {
        this.courseName = courseName;
    }

    public String getInstructorName() {
        return instructorName;
    }

    public void setInstructorName(String instructorName) {
        this.instructorName = instructorName;
    }

    public String getRawSchedule() {
        return rawSchedule;
    }

    public void setRawSchedule(String rawSchedule) {
        this.rawSchedule = rawSchedule;
    }

    public String getRoom() {
        return room;
    }

    public void setRoom(String room) {
        this.room = room;
    }

    public String getTargetGroup() {
        return targetGroup;
    }

    public void setTargetGroup(String targetGroup) {
        this.targetGroup = targetGroup;
    }

    public Map<String, String> getSchedule() {
        return schedule;
    }

    public void addSchedule(String dayOfWeek, String timeSlot) {
        this.schedule.put(dayOfWeek, timeSlot);
    }
}
