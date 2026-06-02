package attendance.ui;

import javafx.fxml.FXML;
import javafx.fxml.Initializable;
import javafx.scene.control.*;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.net.URL;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.*;

public class StudentDashboard implements Initializable {

    // ── FXML Bindings ────────────────────────────────────────────────────────────
    @FXML
    private Label userNameLabel;
    @FXML
    private Label dateTimeLabel;
    @FXML
    private Label totalAbsencesLabel;
    @FXML
    private Label groupLabel;
    @FXML
    private VBox contentBox; // renamed from availableClassesBox

    private attendance.model.Student cachedStudent;
    private Set<String> cachedLogKeys = new HashSet<>();

    /** Semester start date – adjust as needed */
    private static final LocalDate SEMESTER_START = LocalDate.of(2026, 4, 1);

    // ── Lifecycle ────────────────────────────────────────────────────────────────

    @Override
    public void initialize(URL url, ResourceBundle rb) {
        setupDateHeader();
        loadStudentData();
    }

    private void setupDateHeader() {
        String date = LocalDate.now()
                .format(DateTimeFormatter.ofPattern("EEEE, MMM d, yyyy"));
        String time = LocalTime.now()
                .format(DateTimeFormatter.ofPattern(" – HH:mm"));
        dateTimeLabel.setText(date + time);
    }

    // ── Data loading ─────────────────────────────────────────────────────────────

    private void loadStudentData() {
        String currentId = MainApp.getCurrentUserId();
        if (currentId == null)
            return;

        try {
            cachedStudent = attendance.service.RemoteService.getStudent(currentId);
        } catch (Exception e) {
            e.printStackTrace();
        }

        if (cachedStudent != null) {
            userNameLabel.setText(cachedStudent.getFullName());
            groupLabel.setText(cachedStudent.getGroup());
            List<AbsenceRecord> absences = buildAbsenceRecords(cachedStudent);
            totalAbsencesLabel.setText(String.valueOf(absences.size()));
            showCheckIn(); // default view
        }
    }

    // ── Absence helpers
    // ───────────────────────────────────────────────────────────

    /**
     * Returns one AbsenceRecord per (date × course) that was scheduled but has
     * NO attendance log entry. Only goes up to (but not including) today.
     */
    private List<AbsenceRecord> buildAbsenceRecords(attendance.model.Student student) {
        List<attendance.model.Course> enrolled = enrolledCourses(student);
        List<String[]> logs;
        try {
            logs = attendance.service.RemoteService.getAttendance(student.getId());
        } catch (Exception e) {
            logs = new ArrayList<>();
        }
        
        cachedLogKeys.clear();
        for (String[] row : logs) {
            // key: date|courseCode
            cachedLogKeys.add(row[1] + "|" + row[3].toLowerCase());
        }

        List<AbsenceRecord> absences = new ArrayList<>();
        LocalDate today = LocalDate.now();

        for (LocalDate d = SEMESTER_START; d.isBefore(today); d = d.plusDays(1)) {
            String dayAbbr = dayAbbr(d);
            for (attendance.model.Course c : enrolled) {
                if (scheduledOn(c, dayAbbr)) {
                    String key = d + "|" + c.getCourseCode().toLowerCase();
                    if (!cachedLogKeys.contains(key)) {
                        absences.add(new AbsenceRecord(d, c));
                    }
                }
            }
        }
        return absences;
    }

    /** Counts absences per course code. */
    private Map<String, Integer> absenceCountPerCourse(List<AbsenceRecord> records) {
        Map<String, Integer> map = new LinkedHashMap<>();
        for (AbsenceRecord r : records) {
            map.merge(r.course.getCourseCode(), 1, Integer::sum);
        }
        return map;
    }

    // ── View: Check-In
    // ────────────────────────────────────────────────────────────

    /**
     * Shows ONLY courses whose schedule window overlaps right now AND whose
     * day matches today.
     */
    @FXML
    private void showCheckIn() {
        contentBox.getChildren().clear();
        addSectionTitle("Available for Check-In", "Sessions active at this moment");

        if (cachedStudent == null)
            return;

        LocalTime now = LocalTime.now();
        LocalDate today = LocalDate.now();
        String todayStr = today.toString();
        String dayAbbr = dayAbbr(today);

        List<attendance.model.Course> enrolled = enrolledCourses(cachedStudent);
        boolean anyShown = false;

        for (attendance.model.Course course : enrolled) {
            if (!scheduledOn(course, dayAbbr))
                continue;
            if (!activeNow(course, now))
                continue; // ← time-window check

            anyShown = true;
            boolean checkedIn = cachedLogKeys.contains(todayStr + "|" + course.getCourseCode().toLowerCase());

            HBox row = buildRow(
                    course.getCourseCode() + " – " + course.getCourseName(),
                    course.getInstructorName(),
                    course.getRoom(),
                    timeRange(course));

            Button btn = new Button(checkedIn ? "✓ Checked-In" : "Check-In");
            btn.getStyleClass().add(checkedIn ? "btn-done" : "btn-primary");
            btn.setDisable(checkedIn);
            if (!checkedIn)
                btn.setOnAction(e -> goToKiosk());

            row.getChildren().add(btn);
            contentBox.getChildren().add(row);
        }

        if (!anyShown) {
            contentBox.getChildren().add(emptyState("No active sessions right now.",
                    "Check back during your scheduled class time."));
        }
    }

    // ── View: Absences
    // ────────────────────────────────────────────────────────────

    /**
     * Shows ONE row per course with absence count, then expandable dates.
     */
    @FXML
    private void showAbsence() {
        contentBox.getChildren().clear();
        addSectionTitle("Absence Record", "Missed sessions per course");

        if (cachedStudent == null)
            return;

        List<AbsenceRecord> all = buildAbsenceRecords(cachedStudent);
        Map<String, Integer> counts = absenceCountPerCourse(all);

        if (all.isEmpty()) {
            contentBox.getChildren().add(emptyState("Perfect attendance!", "No absences recorded this semester."));
            return;
        }

        // Group records by course for the detail list
        Map<String, List<AbsenceRecord>> byCourse = new LinkedHashMap<>();
        for (AbsenceRecord r : all) {
            byCourse.computeIfAbsent(r.course.getCourseCode(), k -> new ArrayList<>()).add(r);
        }

        for (Map.Entry<String, List<AbsenceRecord>> entry : byCourse.entrySet()) {
            String code = entry.getKey();
            List<AbsenceRecord> recs = entry.getValue();
            attendance.model.Course course = recs.get(0).course;
            int count = counts.get(code);

            // Course summary row
            VBox card = new VBox(6);
            card.getStyleClass().add("absence-card");

            HBox header = new HBox(10);
            header.setAlignment(javafx.geometry.Pos.CENTER_LEFT);

            VBox info = new VBox(2);
            Label nameLabel = new Label(code + " – " + course.getCourseName());
            nameLabel.getStyleClass().add("class-name");
            Label instrLabel = new Label(course.getInstructorName());
            instrLabel.getStyleClass().add("class-teacher");
            info.getChildren().addAll(nameLabel, instrLabel);

            Region sp = new Region();
            HBox.setHgrow(sp, Priority.ALWAYS);

            Label badge = new Label(count + (count == 1 ? " absence" : " absences"));
            badge.getStyleClass().add("absence-badge");

            header.getChildren().addAll(info, sp, badge);
            card.getChildren().add(header);

            // Dates sub-list
            for (AbsenceRecord r : recs) {
                Label dateLabel = new Label("• " + r.date.format(DateTimeFormatter.ofPattern("EEEE, MMM d yyyy")));
                dateLabel.getStyleClass().add("absence-date");
                card.getChildren().add(dateLabel);
            }

            contentBox.getChildren().add(card);
        }
    }

    // ── View: Justify
    // ─────────────────────────────────────────────────────────────

    /**
     * Shows only absences that occurred within the last 72 hours (i.e. today-3 days
     * up to yesterday), so students can still file a justification.
     */
    @FXML
    private void showJustify() {
        contentBox.getChildren().clear();
        addSectionTitle("Submit Justification", "Absences within the last 72 hours");

        if (cachedStudent == null)
            return;

        LocalDate cutoff = LocalDate.now().minusDays(3); // 72 h window

        List<AbsenceRecord> justifiable = new ArrayList<>();
        for (AbsenceRecord r : buildAbsenceRecords(cachedStudent)) {
            // date must be within [cutoff, yesterday]
            if (!r.date.isBefore(cutoff) && r.date.isBefore(LocalDate.now())) {
                justifiable.add(r);
            }
        }

        if (justifiable.isEmpty()) {
            contentBox.getChildren().add(emptyState("Nothing to justify.",
                    "No absent sessions in the last 72 hours."));
            return;
        }

        for (AbsenceRecord r : justifiable) {
            long hoursAgo = ChronoUnit.HOURS.between(r.date.atStartOfDay(), LocalDate.now().atStartOfDay());

            HBox row = buildRow(
                    r.course.getCourseCode() + " – " + r.course.getCourseName(),
                    r.date.format(DateTimeFormatter.ofPattern("EEEE, MMM d yyyy")),
                    "~" + hoursAgo + "h ago",
                    timeRange(r.course));

            Button btn = new Button("Justify");
            btn.getStyleClass().add("btn-primary");
            btn.setOnAction(e -> openJustificationDialog(r));
            row.getChildren().add(btn);
            contentBox.getChildren().add(row);
        }
    }

    // ── Justification dialog
    // ──────────────────────────────────────────────────────

    private void openJustificationDialog(AbsenceRecord record) {
        Dialog<String> dialog = new Dialog<>();
        dialog.setTitle("Submit Justification");
        dialog.setHeaderText(record.course.getCourseName() + " – "
                + record.date.format(DateTimeFormatter.ofPattern("MMM d, yyyy")));

        ButtonType submitType = new ButtonType("Submit", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(submitType, ButtonType.CANCEL);

        TextArea area = new TextArea();
        area.setPromptText("Describe your reason for absence…");
        area.setWrapText(true);
        area.setPrefRowCount(5);
        dialog.getDialogPane().setContent(area);

        dialog.setResultConverter(btn -> btn == submitType ? area.getText() : null);
        dialog.showAndWait().ifPresent(reason -> {
            if (!reason.isBlank()) {
                try {
                    attendance.service.RemoteService.submitJustification(
                        cachedStudent.getId(), record.course.getCourseCode(), record.date.toString(), reason
                    );
                } catch (Exception ex) { ex.printStackTrace(); }
                showAlert(Alert.AlertType.INFORMATION, "Justification submitted.",
                        "Your request has been recorded and is pending review.");
            }
        });
    }

    // ── Navigation
    // ────────────────────────────────────────────────────────────────

    @FXML
    private void goToKiosk() {
        try {
            MainApp.setRoot("kiosk");
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    @FXML
    private void handleLogout() {
        try {
            MainApp.setCurrentUserId(null);
            MainApp.setRoot("login");
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    // ── Schedule helpers
    // ──────────────────────────────────────────────────────────

    private List<attendance.model.Course> enrolledCourses(attendance.model.Student student) {
        List<attendance.model.Course> all;
        try {
            all = attendance.service.RemoteService.getCourses(student.getGroup());
        } catch (Exception e) {
            all = new ArrayList<>();
        }
        List<attendance.model.Course> result = new ArrayList<>();
        for (attendance.model.Course c : all) {
            if (student.getEnrolledCourses().contains(c.getCourseCode()))
                result.add(c);
        }
        return result;
    }

    /** True if the course is scheduled on this abbreviated day (mon, tue, …). */
    private boolean scheduledOn(attendance.model.Course course, String dayAbbr) {
        String schedule = course.getRawSchedule();
        if (schedule == null || schedule.isEmpty())
            return false;
        String daysPart = schedule.split(" ")[0].toLowerCase();
        if (daysPart.contains(dayAbbr))
            return true;
        if (daysPart.equals("mon-wed") && (dayAbbr.equals("mon") || dayAbbr.equals("tue") || dayAbbr.equals("wed")))
            return true;
        if (daysPart.equals("tue-thu") && (dayAbbr.equals("tue") || dayAbbr.equals("wed") || dayAbbr.equals("thu")))
            return true;
        if (daysPart.equals("mon-fri") && !dayAbbr.equals("sat") && !dayAbbr.equals("sun"))
            return true;
        return false;
    }

    /** True if right now falls within the course's time window. */
    private boolean activeNow(attendance.model.Course course, LocalTime now) {
        String schedule = course.getRawSchedule();
        if (schedule == null || schedule.isEmpty())
            return false;
        String[] parts = schedule.split(" ");
        if (parts.length < 2)
            return false;
        String[] times = parts[1].split("-");
        if (times.length < 2)
            return false;
        try {
            LocalTime start = LocalTime.parse(times[0]);
            LocalTime end = LocalTime.parse(times[1]);
            return !now.isBefore(start) && !now.isAfter(end);
        } catch (Exception e) {
            return false;
        }
    }

    private String timeRange(attendance.model.Course course) {
        String s = course.getRawSchedule();
        if (s == null || s.isEmpty())
            return "";
        String[] parts = s.split(" ");
        return parts.length >= 2 ? parts[1] : "";
    }

    private String dayAbbr(LocalDate date) {
        return date.getDayOfWeek().toString().substring(0, 3).toLowerCase();
    }

    // ── UI builders
    // ───────────────────────────────────────────────────────────────

    private void addSectionTitle(String title, String sub) {
        VBox header = new VBox(2);
        Label t = new Label(title);
        t.getStyleClass().add("section-title");
        Label s = new Label(sub);
        s.getStyleClass().add("section-sub");
        header.getChildren().addAll(t, s);
        contentBox.getChildren().add(header);
    }

    /** Builds a base row (details + spacer + tag). Caller appends action button. */
    private HBox buildRow(String title, String sub, String tag1, String tag2) {
        HBox row = new HBox(10);
        row.getStyleClass().add("class-row");
        row.setAlignment(javafx.geometry.Pos.CENTER_LEFT);

        VBox details = new VBox(2);
        Label nameL = new Label(title);
        nameL.getStyleClass().add("class-name");
        Label subL = new Label(sub);
        subL.getStyleClass().add("class-teacher");
        details.getChildren().addAll(nameL, subL);

        Region sp = new Region();
        HBox.setHgrow(sp, Priority.ALWAYS);

        Label t1 = new Label(tag1);
        t1.getStyleClass().add("class-room");
        Label t2 = new Label(tag2);
        t2.getStyleClass().add("class-room");

        row.getChildren().addAll(details, sp, t1, t2);
        return row;
    }

    private VBox emptyState(String headline, String detail) {
        VBox box = new VBox(6);
        box.setAlignment(javafx.geometry.Pos.CENTER);
        box.setStyle("-fx-padding: 40 0;");
        Label h = new Label(headline);
        h.setStyle("-fx-font-size: 14px; -fx-font-weight: bold; -fx-text-fill: #2ecc71;");
        Label d = new Label(detail);
        d.setStyle("-fx-text-fill: #888; -fx-font-style: italic;");
        box.getChildren().addAll(h, d);
        return box;
    }

    private void showAlert(Alert.AlertType type, String header, String content) {
        Alert a = new Alert(type);
        a.setHeaderText(header);
        a.setContentText(content);
        a.showAndWait();
    }

    private static class AbsenceRecord {
        final LocalDate date;
        final attendance.model.Course course;

        AbsenceRecord(LocalDate date, attendance.model.Course course) {
            this.date = date;
            this.course = course;
        }
    }


    // ── Face Enrollment (integrated from kiosk branch) ───────────────────────────

    @FXML
    private void enrollFace() {
        if (cachedStudent == null) return;

        // Block re-enrollment: if a face vector already exists on server or local, deny it
        attendance.model.FaceHash existing = null;
        if (attendance.config.AppConfig.isStudentMode()) {
            try {
                existing = attendance.service.RemoteService.getFaceVector(cachedStudent.getId());
            } catch (Exception e) {
                // fall back to local check
            }
        }
        if (existing == null) {
            existing = attendance.security.FaceEnrollmentService.loadFaceHash(cachedStudent.getId());
        }

        if (existing != null) {
            showAlert(Alert.AlertType.ERROR, "Already Enrolled",
                "Your face is already enrolled. Contact an admin to reset it.");
            return;
        }

        showAlert(Alert.AlertType.INFORMATION, "Enrolling Face",
            "Look straight at the camera and hold still. This will take ~3 seconds.");
        new Thread(() -> {
            try {
                nu.pattern.OpenCV.loadShared();
                attendance.security.FaceEnrollmentService service =
                    new attendance.security.FaceEnrollmentService();
                service.enrollStudent(cachedStudent);

                // Sync with server if in student mode
                if (attendance.config.AppConfig.isStudentMode() && cachedStudent.getFaceHash() != null) {
                    double[] vector = cachedStudent.getFaceHash().getFeatureVector();
                    boolean uploaded = attendance.service.RemoteService.uploadFaceVector(cachedStudent.getId(), vector);
                    if (!uploaded) {
                        throw new java.io.IOException("Face enrolled locally but failed to synchronize with central server.");
                    }
                }

                javafx.application.Platform.runLater(() ->
                    showAlert(Alert.AlertType.INFORMATION, "Success!",
                        "Face enrolled for " + cachedStudent.getFullName() + ". You can now use the kiosk check-in."));
            } catch (Exception e) {
                javafx.application.Platform.runLater(() ->
                    showAlert(Alert.AlertType.ERROR, "Enrollment Failed", e.getMessage()));
            }
        }).start();
    }
}