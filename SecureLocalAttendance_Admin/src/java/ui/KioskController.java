package attendance.ui;

import attendance.AttendanceSession;
import attendance.data.DatabaseManager;
import attendance.exception.FaceMismatchException;
import attendance.exception.NetworkSpoofingException;
import attendance.exception.SessionExpiredException;
import attendance.model.FaceHash;
import attendance.model.Student;
import attendance.security.FaceEnrollmentService;
import attendance.security.FaceRecognitionService;
import attendance.security.NetworkValidator;
import javafx.animation.PauseTransition;
import javafx.application.Platform;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.util.Duration;
import org.opencv.core.Mat;
import org.opencv.core.MatOfByte;
import org.opencv.imgcodecs.Imgcodecs;
import org.opencv.videoio.VideoCapture;

import java.io.ByteArrayInputStream;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.List;

/**
 * Kiosk check-in screen (Admin Host version).
 */
public class KioskController {

    @FXML private ImageView cameraView;
    @FXML private Label statusLabel;
    @FXML private Button captureBtn;

    private VideoCapture camera;
    private Thread cameraThread;

    private final Object cameraLock = new Object();
    private volatile boolean running = false;

    private final FaceRecognitionService faceService   = new FaceRecognitionService();
    private final NetworkValidator       networkValidator = new NetworkValidator();

    @FXML
    public void initialize() {
        nu.pattern.OpenCV.loadShared();
        startCamera();
    }

    private void startCamera() {
        if (camera != null && camera.isOpened()) camera.release();
        try { Thread.sleep(500); } catch (InterruptedException ignored) {}

        camera = new VideoCapture(0);
        if (!camera.isOpened()) {
            setStatus("ERROR: Cannot open webcam.");
            return;
        }

        running = true;
        cameraThread = new Thread(() -> {
            Mat frame = new Mat();
            while (running) {
                synchronized (cameraLock) {
                    camera.read(frame);
                }
                if (!frame.empty()) {
                    Image img = matToImage(frame);
                    Platform.runLater(() -> cameraView.setImage(img));
                }
                try { Thread.sleep(33); } catch (InterruptedException e) { break; }
            }
        }, "camera-feed-thread");
        cameraThread.setDaemon(true);
        cameraThread.start();

        setStatus("Align your face within the frame, then press Capture.");
    }

    public void shutdown() {
        running = false;
        if (cameraThread != null) {
            cameraThread.interrupt();
        }
        synchronized (cameraLock) {
            if (camera != null && camera.isOpened()) {
                camera.release();
            }
        }
    }

    @FXML
    public void captureFace() {
        captureBtn.setDisable(true);
        setStatus("Validating network...");

        Task<Void> task = new Task<>() {
            @Override
            protected Void call() {
                try {
                    networkValidator.verifyLocalPresence();
                } catch (NetworkSpoofingException e) {
                    setStatusAndReenable("DENIED: " + e.getMessage());
                    return null;
                } catch (Exception e) {
                    System.err.println("[KioskController] Network check failed: " + e.getMessage());
                    setStatusAndReenable("ERROR: Network validation failed.");
                    return null;
                }

                try {
                    AttendanceSession.assertSessionActive();
                } catch (SessionExpiredException e) {
                    setStatusAndReenable("DENIED: Session expired — " + e.getMessage());
                    return null;
                } catch (Exception e) {
                    System.err.println("[KioskController] Session check failed: " + e.getMessage());
                    setStatusAndReenable("ERROR: Could not validate session.");
                    return null;
                }

                Platform.runLater(() -> setStatus("Network OK. Loading student record..."));

                String userId = MainApp.getCurrentUserId();
                Student student = loadStudent(userId);
                if (student == null) {
                    setStatusAndReenable("ERROR: Student record not found.");
                    return null;
                }

                FaceHash storedHash = loadFaceHash(userId);
                if (storedHash == null) {
                    setStatusAndReenable("No face enrolled. Ask an admin to enroll your face first.");
                    return null;
                }
                student.setFaceHash(storedHash);

                Platform.runLater(() -> setStatus("Extracting facial features..."));
                FaceHash liveHash = captureLiveHash();
                if (liveHash == null) {
                    setStatusAndReenable("No face detected. Look directly at the camera and try again.");
                    return null;
                }

                double scoreVal = 1.0;
                try {
                    scoreVal = faceService.verifyStudentFace(student, liveHash);
                } catch (FaceMismatchException e) {
                    setStatusAndReenable("DENIED: " + e.getMessage());
                    return null;
                } catch (Exception e) {
                    System.err.println("[KioskController] Face verification error: " + e.getMessage());
                    setStatusAndReenable("ERROR: Face verification failed unexpectedly.");
                    return null;
                }

                final double finalScore = scoreVal;
                Platform.runLater(() -> setStatus(
                    String.format("Face matched (%.0f%%). Logging attendance...", finalScore * 100)
                ));

                String courseId = getActiveCourseId(student);
                if (courseId == null) {
                    setStatusAndReenable("No active course session right now.");
                    return null;
                }

                String ipAddress = getLocalIpAddress();
                recordAttendance(student, userId, courseId, ipAddress);
                return null;
            }
        };

        Thread t = new Thread(task);
        t.setDaemon(true);
        t.start();
    }

    @FXML
    public void cancelCheckIn() {
        shutdown();
        try {
            MainApp.setRoot("admin");
        } catch (Exception e) {
            System.err.println("[KioskController] Navigation error: " + e.getMessage());
        }
    }

    private Student loadStudent(String userId) {
        return DatabaseManager.getStudentById(userId, DatabaseManager.STUDENTS_CSV);
    }

    private FaceHash loadFaceHash(String userId) {
        return FaceEnrollmentService.loadFaceHash(userId);
    }

    private void recordAttendance(Student student, String userId,
                                   String courseId,  String ipAddress) {
        boolean alreadyChecked = DatabaseManager.hasAttendanceRecord(
            userId, LocalDate.now().toString(), courseId);
        if (alreadyChecked) {
            setStatusAndReenable("Already checked in for this session today.");
            return;
        }

        boolean success;
        try {
            DatabaseManager.logAttendance(
                userId,
                LocalDate.now().toString(),
                LocalTime.now().toString(),
                courseId,
                "PRESENT",
                ipAddress
            );
            success = true;
        } catch (Exception e) {
            System.err.println("[KioskController] DatabaseManager.logAttendance failed: " + e.getMessage());
            setStatusAndReenable("ERROR: Could not write attendance record.");
            return;
        }

        if (success) {
            Platform.runLater(() -> {
                setStatus("✓ Attendance recorded for " + student.getFullName() + "!");
                captureBtn.setDisable(false);

                PauseTransition pause = new PauseTransition(Duration.seconds(2));
                pause.setOnFinished(ev -> {
                    try { MainApp.setRoot("admin"); }
                    catch (Exception e) { System.err.println("[KioskController] Navigation error: " + e.getMessage()); }
                });
                pause.play();
            });
        } else {
            setStatusAndReenable("Failed to record attendance. You might already be checked in.");
        }
    }

    private FaceHash captureLiveHash() {
        org.opencv.objdetect.CascadeClassifier detector = loadDetector();
        if (detector == null) return null;

        Mat frame = new Mat();
        for (int i = 0; i < 10; i++) {
            synchronized (cameraLock) {
                camera.read(frame);
            }
            if (frame.empty()) continue;

            double[] vector = extractVector(frame, detector);
            if (vector != null) return new FaceHash(vector);

            try { Thread.sleep(50); } catch (InterruptedException ignored) {}
        }
        return null;
    }

    private org.opencv.objdetect.CascadeClassifier loadDetector() {
        try {
            java.io.InputStream in =
                getClass().getResourceAsStream("/opencv/haarcascade_frontalface_default.xml");
            if (in == null)
                in = getClass().getResourceAsStream("/haarcascade_frontalface_default.xml");
            if (in == null) return null;

            java.io.File tmp = java.io.File.createTempFile("cascade_kiosk_", ".xml");
            tmp.deleteOnExit();
            java.nio.file.Files.copy(
                in, tmp.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);

            org.opencv.objdetect.CascadeClassifier c =
                new org.opencv.objdetect.CascadeClassifier();
            c.load(tmp.getAbsolutePath());
            return c;
        } catch (Exception e) {
            System.err.println("[KioskController] Could not load cascade: " + e.getMessage());
            return null;
        }
    }

    private double[] extractVector(Mat frame,
                                    org.opencv.objdetect.CascadeClassifier detector) {
        Mat gray = new Mat();
        org.opencv.imgproc.Imgproc.cvtColor(
            frame, gray, org.opencv.imgproc.Imgproc.COLOR_BGR2GRAY);
        org.opencv.imgproc.Imgproc.equalizeHist(gray, gray);

        org.opencv.core.MatOfRect faces = new org.opencv.core.MatOfRect();
        detector.detectMultiScale(gray, faces, 1.1, 5, 0,
            new org.opencv.core.Size(80, 80), new org.opencv.core.Size());

        org.opencv.core.Rect[] arr = faces.toArray();
        if (arr.length == 0) return null;

        org.opencv.core.Rect largest = arr[0];
        for (org.opencv.core.Rect r : arr)
            if (r.width * r.height > largest.width * largest.height) largest = r;

        Mat roi     = new Mat(gray, largest);
        Mat resized = new Mat();
        org.opencv.imgproc.Imgproc.resize(roi, resized, new org.opencv.core.Size(64, 64));

        double[] vector = new double[64 * 64];
        for (int r = 0; r < 64; r++)
            for (int c = 0; c < 64; c++)
                vector[r * 64 + c] = resized.get(r, c)[0];

        double norm = 0;
        for (double v : vector) norm += v * v;
        norm = Math.sqrt(norm);
        if (norm > 0) for (int i = 0; i < vector.length; i++) vector[i] /= norm;

        return vector;
    }

    private String getActiveCourseId(Student student) {
        LocalDate today = LocalDate.now();
        LocalTime now   = LocalTime.now();

        String dayAbbr = today.getDayOfWeek().name().substring(0, 3).toLowerCase();

        List<attendance.model.Course> courses = DatabaseManager.loadCourses(DatabaseManager.COURSES_CSV);

        for (attendance.model.Course c : courses) {
            if (!student.getEnrolledCourses().contains(c.getCourseCode())) continue;

            String sched = c.getRawSchedule();
            if (sched == null || sched.isBlank()) continue;

            String[] parts = sched.trim().split("\\s+");
            if (parts.length < 2) continue;

            if (!dayMatches(parts[0], dayAbbr)) continue;

            String[] times = parts[1].split("-");
            if (times.length < 2) continue;

            try {
                LocalTime start = LocalTime.parse(times[0]);
                LocalTime end   = LocalTime.parse(times[1]);
                if (!now.isBefore(start) && !now.isAfter(end)) return c.getCourseCode();
            } catch (Exception ignored) {
                System.err.println("[KioskController] Unparseable time in schedule: " + parts[1]);
            }
        }
        return null;
    }

    private boolean dayMatches(String schedDay, String dayAbbr) {
        String sd = schedDay.toLowerCase();
        if (sd.equals(dayAbbr)) return true;

        if (sd.contains("-")) {
            String[] bounds = sd.split("-");
            if (bounds.length == 2) {
                return bounds[0].equals(dayAbbr) || bounds[1].equals(dayAbbr);
            }
        }
        return false;
    }

    private String getLocalIpAddress() {
        try {
            Enumeration<NetworkInterface> ifaces = NetworkInterface.getNetworkInterfaces();
            while (ifaces.hasMoreElements()) {
                NetworkInterface iface = ifaces.nextElement();
                if (iface.isLoopback() || !iface.isUp()) continue;
                Enumeration<InetAddress> addrs = iface.getInetAddresses();
                while (addrs.hasMoreElements()) {
                    InetAddress addr = addrs.nextElement();
                    if (!addr.isLoopbackAddress() && addr instanceof java.net.Inet4Address)
                        return addr.getHostAddress();
                }
            }
        } catch (Exception e) {
            System.err.println("[KioskController] Could not determine local IP: " + e.getMessage());
        }
        return "127.0.0.1";
    }

    private Image matToImage(Mat frame) {
        MatOfByte mob = new MatOfByte();
        Imgcodecs.imencode(".png", frame, mob);
        return new Image(new ByteArrayInputStream(mob.toArray()));
    }

    private void setStatusAndReenable(String msg) {
        Platform.runLater(() -> {
            statusLabel.setText(msg);
            captureBtn.setDisable(false);
        });
    }

    private void setStatus(String msg) {
        if (Platform.isFxApplicationThread()) {
            statusLabel.setText(msg);
        } else {
            Platform.runLater(() -> statusLabel.setText(msg));
        }
    }
}
