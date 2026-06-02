package attendance.model;

import java.util.ArrayList;
import java.util.List;

public class Student extends User {
    private static final long serialVersionUID = 1L;
    
    private String group;
    private int year;
    private String department;
    private int totalAbsences;
    private FaceHash faceHash;
    private List<String> enrolledCourses;

    public Student(String userId, String fullName, String email, String group, int year, String department) {
        super(userId, fullName, email);
        this.group = group;
        this.year = year;
        this.department = department;
        this.totalAbsences = 0;
        this.enrolledCourses = new ArrayList<>();
    }

    public String getGroup() {
        return group;
    }

    public void setGroup(String group) {
        this.group = group;
    }

    public int getYear() {
        return year;
    }

    public void setYear(int year) {
        this.year = year;
    }

    public String getDepartment() {
        return department;
    }

    public void setDepartment(String department) {
        this.department = department;
    }

    public int getTotalAbsences() {
        return totalAbsences;
    }

    public void setTotalAbsences(int totalAbsences) {
        this.totalAbsences = totalAbsences;
    }

    public FaceHash getFaceHash() {
        return faceHash;
    }

    public void setFaceHash(FaceHash faceHash) {
        this.faceHash = faceHash;
    }

    public List<String> getEnrolledCourses() {
        return enrolledCourses;
    }

    public void addCourse(String courseId) {
        if (!enrolledCourses.contains(courseId)) {
            enrolledCourses.add(courseId);
        }
    }

    @Override
    public String getRole() {
        return "STUDENT";
    }
}
