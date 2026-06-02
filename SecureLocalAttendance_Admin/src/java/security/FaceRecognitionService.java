package attendance.security;

import attendance.exception.FaceMismatchException;
import attendance.model.FaceHash;
import attendance.model.Student;

public class FaceRecognitionService {
    private static final double SIMILARITY_THRESHOLD = 0.85;

    /**
     * Validates a student's face hash against the captured temporary face hash from the webcam.
     * @param student The student being verified
     * @param capturedHash The temporarily captured face hash
     * @return the match score if successful
     * @throws FaceMismatchException if similarity is below threshold
     */
    public double verifyStudentFace(Student student, FaceHash capturedHash) throws FaceMismatchException {
        FaceHash storedHash = student.getFaceHash();
        if (storedHash == null) {
            throw new FaceMismatchException("Student has no enrolled face data.");
        }

        double similarity = storedHash.compare(capturedHash);

        if (similarity < SIMILARITY_THRESHOLD) {
            throw new FaceMismatchException("Face not recognized. Similarity score: " + similarity + ". Please try again.");
        }

        return similarity;
    }
}
