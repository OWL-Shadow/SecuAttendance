package attendance.model;

import java.util.HashSet;
import java.util.Set;

public class Admin extends User {
    private static final long serialVersionUID = 1L;
    
    private int level;
    private Set<String> managedCourses;

    public Admin(String userId, String fullName, String email, int level) {
        super(userId, fullName, email);
        this.level = level;
        this.managedCourses = new HashSet<>();
    }

    public int getLevel() {
        return level;
    }

    public void setLevel(int level) {
        this.level = level;
    }

    public Set<String> getManagedCourses() {
        return managedCourses;
    }

    public void addManagedCourse(String courseId) {
        this.managedCourses.add(courseId);
    }

    @Override
    public String getRole() {
        return "ADMIN";
    }
}
