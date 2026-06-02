package attendance.security;

import attendance.data.DatabaseManager;
import attendance.model.FaceHash;
import attendance.model.Student;
import org.opencv.core.*;
import org.opencv.imgproc.Imgproc;
import org.opencv.objdetect.CascadeClassifier;
import org.opencv.videoio.VideoCapture;

import java.io.*;
import java.nio.file.Files;
import java.nio.file.Paths;

/**
 * Handles one-time face enrollment for a student.
 * Captures N frames from the webcam, extracts a feature vector from each,
 * averages them into a single FaceHash, and persists it to disk.
 *
 * Place at:
 *   src/main/java/com/enscs/attendance/security/FaceEnrollmentService.java
 */
public class FaceEnrollmentService {

    // Where face vectors are stored: data/faces/<studentId>.fvec
    private static final String FACE_DIR = DatabaseManager.DATA_DIR + File.separator + "faces";

    // Number of frames to average during enrollment (more = more stable hash)
    private static final int ENROLLMENT_FRAMES = 10;

    private final CascadeClassifier faceDetector;

    public FaceEnrollmentService() {
        // Load the Haar cascade for frontal face detection
        // OpenCV ships this XML inside the jar via openpnp — extract it first
        faceDetector = new CascadeClassifier();
        String cascadePath = extractCascade("haarcascade_frontalface_default.xml");
        if (cascadePath == null || !faceDetector.load(cascadePath)) {
            throw new RuntimeException("Failed to load Haar cascade. Check OpenCV setup.");
        }

        // Make sure faces directory exists
        new File(FACE_DIR).mkdirs();
    }

    /**
     * Opens the webcam, captures ENROLLMENT_FRAMES frames with a detected face,
     * builds an averaged FaceHash, assigns it to the student, and saves it to disk.
     *
     * @param student The student to enroll
     * @throws IOException if the face vector can't be saved
     * @throws IllegalStateException if the webcam can't be opened or no face is detected
     */
    public void enrollStudent(Student student) throws IOException {
        nu.pattern.OpenCV.loadShared(); // openpnp loader

        VideoCapture camera = new VideoCapture(0);
        if (!camera.isOpened()) {
            throw new IllegalStateException("Cannot open webcam for enrollment.");
        }

        try {
            double[] sumVector = null;
            int framesCollected = 0;
            int attempts = 0;
            final int MAX_ATTEMPTS = 60; // ~2 seconds at 30fps

            Mat frame = new Mat();

            while (framesCollected < ENROLLMENT_FRAMES && attempts < MAX_ATTEMPTS) {
                camera.read(frame);
                if (frame.empty()) { attempts++; continue; }

                double[] vector = extractFeatureVector(frame);
                if (vector != null) {
                    if (sumVector == null) sumVector = new double[vector.length];
                    for (int i = 0; i < vector.length; i++) sumVector[i] += vector[i];
                    framesCollected++;
                }
                attempts++;
            }

            if (sumVector == null || framesCollected == 0) {
                throw new IllegalStateException("No face detected during enrollment. Ensure good lighting and look at the camera.");
            }

            // Average the vectors
            for (int i = 0; i < sumVector.length; i++) {
                sumVector[i] /= framesCollected;
            }

            FaceHash hash = new FaceHash(sumVector);
            student.setFaceHash(hash);
            
            // Only save face hash locally if NOT in student mode
            if (!attendance.config.AppConfig.isStudentMode()) {
                saveFaceHash(student.getId(), sumVector);
            }

        } finally {
            camera.release();
        }
    }

    /**
     * Loads a previously saved FaceHash for a student from disk.
     * Returns null if no enrollment exists yet.
     */
    public static FaceHash loadFaceHash(String studentId) {
        String path = FACE_DIR + File.separator + studentId + ".fvec";
        File file = new File(path);
        if (!file.exists()) return null;

        try (DataInputStream dis = new DataInputStream(new BufferedInputStream(new FileInputStream(file)))) {
            int length = dis.readInt();
            double[] vector = new double[length];
            for (int i = 0; i < length; i++) vector[i] = dis.readDouble();
            return new FaceHash(vector);
        } catch (IOException e) {
            System.err.println("Failed to load face hash for " + studentId + ": " + e.getMessage());
            return null;
        }
    }

    // ── Internal helpers ─────────────────────────────────────────────────────────

    /**
     * Detects a face in the frame and returns a normalized feature vector.
     * Returns null if no face is detected.
     *
     * Strategy: detect face ROI → resize to 64x64 → flatten to 1D double array → L2-normalize.
     * Simple but effective for cosine similarity comparison via FaceHash.compare().
     */
    private double[] extractFeatureVector(Mat frame) {
        Mat gray = new Mat();
        Imgproc.cvtColor(frame, gray, Imgproc.COLOR_BGR2GRAY);
        Imgproc.equalizeHist(gray, gray); // improve contrast

        MatOfRect faces = new MatOfRect();
        faceDetector.detectMultiScale(
            gray, faces,
            1.1,   // scaleFactor
            5,     // minNeighbors — higher = fewer false positives
            0,
            new Size(80, 80),  // minSize
            new Size()         // maxSize (no limit)
        );

        Rect[] faceArray = faces.toArray();
        if (faceArray.length == 0) return null;

        // Use the largest detected face
        Rect largest = faceArray[0];
        for (Rect r : faceArray) {
            if (r.width * r.height > largest.width * largest.height) largest = r;
        }

        // Crop and resize to fixed 64x64
        Mat faceROI = new Mat(gray, largest);
        Mat resized = new Mat();
        Imgproc.resize(faceROI, resized, new Size(64, 64));

        // Flatten to double[]
        int total = 64 * 64;
        double[] vector = new double[total];
        for (int row = 0; row < 64; row++) {
            for (int col = 0; col < 64; col++) {
                vector[row * 64 + col] = resized.get(row, col)[0];
            }
        }

        // L2-normalize so cosine similarity works correctly
        double norm = 0;
        for (double v : vector) norm += v * v;
        norm = Math.sqrt(norm);
        if (norm > 0) for (int i = 0; i < vector.length; i++) vector[i] /= norm;

        return vector;
    }

    public static void saveFaceHash(String studentId, double[] vector) throws IOException {
        // Ensure faces directory exists dynamically
        File dir = new File(FACE_DIR);
        if (!dir.exists()) {
            dir.mkdirs();
        }
        String path = FACE_DIR + File.separator + studentId + ".fvec";
        try (DataOutputStream dos = new DataOutputStream(new BufferedOutputStream(new FileOutputStream(path)))) {
            dos.writeInt(vector.length);
            for (double v : vector) dos.writeDouble(v);
        }
    }

    /**
     * Extracts the Haar cascade XML from the OpenCV jar to a temp file so
     * CascadeClassifier.load() can read it from a real file path.
     */
    private String extractCascade(String resourceName) {
        try {
            InputStream in = getClass().getResourceAsStream("/opencv/" + resourceName);
            if (in == null) {
                // Fallback: try OpenCV's own resource path
                in = getClass().getResourceAsStream("/" + resourceName);
            }
            if (in == null) return null;

            File tmp = File.createTempFile("cascade_", ".xml");
            tmp.deleteOnExit();
            Files.copy(in, tmp.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            return tmp.getAbsolutePath();
        } catch (IOException e) {
            System.err.println("Could not extract cascade: " + e.getMessage());
            return null;
        }
    }
}
