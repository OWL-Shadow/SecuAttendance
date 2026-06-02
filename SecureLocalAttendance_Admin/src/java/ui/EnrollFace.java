package attendance.ui;

import attendance.model.Student;
import attendance.data.DatabaseManager;
import attendance.security.FaceEnrollmentService;

public class EnrollFace {
    public static void main(String[] args) throws Exception {
        nu.pattern.OpenCV.loadShared();
        String studentId = args.length > 0 ? args[0] : "2024101";
        Student student = DatabaseManager.getStudentById(
            studentId,
            DatabaseManager.STUDENTS_CSV
        );
        if (student == null) {
            System.out.println("Student not found: " + studentId);
            return;
        }
        System.out.println("Enrolling face for: " + student.getFullName());
        System.out.println("Look at the camera. Hold still...");
        FaceEnrollmentService service = new FaceEnrollmentService();
        service.enrollStudent(student);
        System.out.println("SUCCESS! Face enrolled for " + student.getFullName());
    }
}
