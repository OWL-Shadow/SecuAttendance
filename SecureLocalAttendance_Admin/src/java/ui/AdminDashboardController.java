package attendance.ui;

import attendance.data.DatabaseManager;
import attendance.model.Student;
import attendance.model.Course;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.fxml.Initializable;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import java.net.URL;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

public class AdminDashboardController implements Initializable {
    @FXML private Label userNameLabel;
    @FXML private StackPane contentStack;
    @FXML private Button navDashboard, navStudents, navAttendance, navExcluded,
                         navAlmost, navJustifications, navTimetable, navStatistics;
    private Button[] allNavBtns;
    private List<Student> allStudents;
    private List<Course> allCourses;
    private Map<String, Student> studentMap;
    private Map<String, Course> courseMap;

    @Override
    public void initialize(URL loc, ResourceBundle res) {
        allNavBtns = new Button[]{navDashboard,navStudents,navAttendance,navExcluded,navAlmost,navJustifications,navTimetable,navStatistics};
        String adminId = MainApp.getCurrentUserId();
        userNameLabel.setText(adminId != null ? "Admin " + adminId : "Admin");
        refreshData();
        showDashboard();
    }

    private void refreshData() {
        allCourses = DatabaseManager.loadCourses(DatabaseManager.COURSES_CSV);
        allStudents = DatabaseManager.loadAllStudentsFromCSV();
        studentMap = allStudents.stream().collect(Collectors.toMap(Student::getId, s->s, (a,b)->a));
        courseMap = allCourses.stream().collect(Collectors.toMap(Course::getCourseCode, c->c, (a,b)->a));
    }

    private void setActive(Button btn) {
        for (Button b : allNavBtns) b.getStyleClass().remove("nav-active");
        btn.getStyleClass().add("nav-active");
    }

    private void showPanel(javafx.scene.Node panel) {
        contentStack.getChildren().setAll(panel);
    }

    // ===== DASHBOARD =====
    @FXML public void showDashboard() {
        setActive(navDashboard); refreshData();
        List<String[]> justifications = DatabaseManager.loadJustifications();
        List<String[]> sessions = DatabaseManager.loadSessions();
        long pending = justifications.stream().filter(j->j.length>=6 && j[5].trim().equalsIgnoreCase("pending")).count();
        List<String[]> excluded = DatabaseManager.getExcludedStudents();
        List<String[]> almost = DatabaseManager.getAlmostExcludedStudents();

        VBox panel = new VBox(16);
        panel.setPadding(new Insets(24, 32, 32, 32));
        panel.getChildren().add(makeTitle("Dashboard", LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE, MMM dd, yyyy"))));

        // Server info bar
        HBox serverBar = new HBox(12); serverBar.setAlignment(Pos.CENTER_LEFT);
        serverBar.setStyle("-fx-background-color:#eff6ff; -fx-background-radius:8; -fx-padding:10 16;");
        serverBar.getChildren().addAll(
            lbl("🌐 Server running at:", "form-label"),
            lbl(MainApp.getServerUrl(), "stat-card-value-blue"));
        panel.getChildren().add(serverBar);

        HBox stats = new HBox(16);
        stats.getChildren().addAll(
            statCard("Total Students", String.valueOf(allStudents.size()), "stat-card-value-blue"),
            statCard("Excluded", String.valueOf(excluded.size()), "stat-card-value-red"),
            statCard("Almost Excluded", String.valueOf(almost.size()), "stat-card-value-orange"),
            statCard("Pending Justif.", String.valueOf(pending), "stat-card-value"),
            statCard("Modules", String.valueOf(allCourses.size()), "stat-card-value-green")
        );
        panel.getChildren().add(stats);

        VBox recentJust = new VBox(8);
        recentJust.getStyleClass().add("section-card");
        recentJust.getChildren().add(lbl("Recent Justifications", "section-title"));
        int count = 0;
        for (String[] j : justifications) {
            if (count >= 5 || j.length < 6) continue;
            Student s = studentMap.get(j[1].trim());
            String name = s != null ? s.getFullName() : j[1].trim();
            HBox row = new HBox(12); row.setAlignment(Pos.CENTER_LEFT);
            row.getStyleClass().add("list-item");
            row.getChildren().addAll(lbl(name,"list-item-title"), lbl(j[4].trim(),"list-item-sub"),
                new Region(){{ HBox.setHgrow(this, Priority.ALWAYS); }},
                lbl(j[5].trim(), "status-" + j[5].trim().toLowerCase()));
            recentJust.getChildren().add(row); count++;
        }
        if (count == 0) recentJust.getChildren().add(lbl("No justifications yet.", "list-item-sub"));

        VBox upcomingSess = new VBox(8);
        upcomingSess.getStyleClass().add("section-card");
        upcomingSess.getChildren().add(lbl("Upcoming Sessions", "section-title"));
        int sc = 0;
        for (String[] sess : sessions) {
            if (sc >= 6 || sess.length < 8) continue;
            Course c = courseMap.get(sess[1].trim());
            String cName = c != null ? c.getCourseName() : sess[1].trim();
            HBox row = new HBox(12); row.setAlignment(Pos.CENTER_LEFT);
            row.getStyleClass().add("list-item");
            row.getChildren().addAll(lbl(cName,"list-item-title"), lbl(sess[2].trim()+" "+sess[3].trim()+"-"+sess[4].trim(),"list-item-sub"),
                lbl(sess[5].trim(),"list-item-sub"));
            upcomingSess.getChildren().add(row); sc++;
        }

        HBox bottom = new HBox(16); HBox.setHgrow(recentJust, Priority.ALWAYS); HBox.setHgrow(upcomingSess, Priority.ALWAYS);
        bottom.getChildren().addAll(recentJust, upcomingSess);
        panel.getChildren().add(bottom);
        ScrollPane sp = new ScrollPane(panel); sp.setFitToWidth(true); sp.setStyle("-fx-background-color:transparent;");
        showPanel(sp);
    }

    // ===== STUDENTS =====
    @FXML public void showStudents() {
        setActive(navStudents); refreshData();
        VBox panel = new VBox(12); panel.setPadding(new Insets(24, 32, 32, 32));
        panel.getChildren().add(makeTitle("Students Management", allStudents.size() + " students registered"));

        TableView<Student> table = new TableView<>(); table.getStyleClass().add("data-table");
        table.setItems(FXCollections.observableArrayList(allStudents));
        table.getColumns().addAll(
            strCol("ID", s->s.getId()), strCol("Name", s->s.getFullName()), strCol("Email", s->s.getEmail()),
            strCol("Dept", s->s.getDepartment()), strCol("Group", s->s.getGroup()),
            strCol("Year", s->String.valueOf(s.getYear())), strCol("Absences", s->String.valueOf(s.getTotalAbsences()))
        );
        VBox.setVgrow(table, Priority.ALWAYS);

        TextField search = new TextField(); search.setPromptText("Search by name or email..."); search.getStyleClass().add("search-field"); search.setMaxWidth(300);
        search.textProperty().addListener((o,ov,nv) -> {
            String q = nv.toLowerCase();
            table.setItems(FXCollections.observableArrayList(allStudents.stream()
                .filter(s->s.getFullName().toLowerCase().contains(q)||s.getEmail().toLowerCase().contains(q)).collect(Collectors.toList())));
        });

        Button addBtn = new Button("+ Add Student"); addBtn.getStyleClass().add("btn-primary");
        addBtn.setOnAction(e -> showAddStudentDialog(table));
        Button delBtn = new Button("Delete Selected"); delBtn.getStyleClass().add("btn-danger");
        delBtn.setOnAction(e -> { Student s = table.getSelectionModel().getSelectedItem();
            if (s != null) { DatabaseManager.deleteStudent(s.getId()); refreshData(); table.setItems(FXCollections.observableArrayList(allStudents)); }
        });
        Button resetFaceBtn = new Button("Reset Face"); resetFaceBtn.getStyleClass().add("btn-warning");
        resetFaceBtn.setOnAction(e -> {
            Student s = table.getSelectionModel().getSelectedItem();
            if (s != null) {
                java.io.File fvec = new java.io.File(
                    attendance.data.DatabaseManager.DATA_DIR
                    + java.io.File.separator + "faces"
                    + java.io.File.separator + s.getId() + ".fvec");
                if (fvec.exists()) {
                    fvec.delete();
                    new javafx.scene.control.Alert(javafx.scene.control.Alert.AlertType.INFORMATION,
                        "Face data reset for " + s.getFullName() + ". They can now re-enroll.").show();
                } else {
                    new javafx.scene.control.Alert(javafx.scene.control.Alert.AlertType.WARNING,
                        "No face enrolled for " + s.getFullName()).show();
                }
            }
        });
        HBox toolbar = new HBox(12, search, new Region(){{ HBox.setHgrow(this, Priority.ALWAYS); }}, addBtn, delBtn, resetFaceBtn);
        toolbar.setAlignment(Pos.CENTER_LEFT);
        panel.getChildren().addAll(toolbar, table);
        showPanel(panel);
    }

    private void showAddStudentDialog(TableView<Student> table) {
        Dialog<Void> d = new Dialog<>(); d.setTitle("Add Student");
        TextField fId=new TextField(),fName=new TextField(),fEmail=new TextField(),fDept=new TextField(),fGroup=new TextField(),fYear=new TextField();
        fId.setPromptText("ID"); fName.setPromptText("Full Name"); fEmail.setPromptText("Email");
        fDept.setPromptText("Department"); fGroup.setPromptText("Group"); fYear.setPromptText("Year");
        VBox form = new VBox(8, lbl("Student ID","form-label"),fId, lbl("Full Name","form-label"),fName,
            lbl("Email","form-label"),fEmail, lbl("Department","form-label"),fDept, lbl("Group","form-label"),fGroup, lbl("Year","form-label"),fYear);
        d.getDialogPane().setContent(form);
        d.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);
        d.setResultConverter(bt -> {
            if (bt == ButtonType.OK && !fId.getText().isEmpty()) {
                DatabaseManager.addStudent(fId.getText(),fName.getText(),fEmail.getText(),fDept.getText(),fGroup.getText(),
                    Integer.parseInt(fYear.getText().isEmpty()?"1":fYear.getText()));
                refreshData(); table.setItems(FXCollections.observableArrayList(allStudents));
            } return null;
        });
        d.showAndWait();
    }

    
    @FXML public void showAttendance() {
        setActive(navAttendance); refreshData();
        List<String[]> attendance = DatabaseManager.loadAllAttendance();
        VBox panel = new VBox(12); panel.setPadding(new Insets(24, 32, 32, 32));
        panel.getChildren().add(makeTitle("Attendance Tracking", attendance.size() + " records"));

        TableView<String[]> table = new TableView<>(); table.getStyleClass().add("data-table");
        table.getColumns().addAll(
            rawCol("Student ID",0), rawCol("Date",1), rawCol("Time In",2), rawCol("Course",3), rawCol("Status",4)
        );
        table.setItems(FXCollections.observableArrayList(attendance));
        VBox.setVgrow(table, Priority.ALWAYS);

        ComboBox<String> courseFilter = new ComboBox<>(); courseFilter.setPromptText("All Courses");
        List<String> cNames = new ArrayList<>(); cNames.add("All Courses");
        allCourses.forEach(c -> cNames.add(c.getCourseCode())); courseFilter.setItems(FXCollections.observableArrayList(cNames));
        DatePicker dp = new DatePicker(); dp.setPromptText("Filter date");

        Runnable filter = () -> {
            String fc = courseFilter.getValue(); LocalDate fd = dp.getValue();
            table.setItems(FXCollections.observableArrayList(attendance.stream()
                .filter(r -> (fc==null||fc.equals("All Courses")||r[3].trim().equals(fc)))
                .filter(r -> (fd==null||r[1].trim().equals(fd.toString()))).collect(Collectors.toList())));
        };
        courseFilter.setOnAction(e -> filter.run()); dp.setOnAction(e -> filter.run());

        Button markAbsent = new Button("Mark All Absent"); markAbsent.getStyleClass().add("btn-warning");
        markAbsent.setOnAction(e -> {
            if (courseFilter.getValue()!=null && dp.getValue()!=null && !courseFilter.getValue().equals("All Courses")) {
                String cId = courseFilter.getValue(); String date = dp.getValue().toString();
                List<String> enrolled = allStudents.stream().filter(s->s.getEnrolledCourses().contains(cId)).map(Student::getId).collect(Collectors.toList());
                DatabaseManager.markAbsentsForSession(date, cId, enrolled);
                showAttendance();
            } else { new Alert(Alert.AlertType.WARNING, "Select a course and date first.").show(); }
        });

        Button export = new Button("Export CSV"); export.getStyleClass().add("btn-success");
        export.setOnAction(e -> {
            String fc = courseFilter.getValue(); String fd = dp.getValue()!=null?dp.getValue().toString():null;
            String path = DatabaseManager.exportAttendanceCSV("All Courses".equals(fc)?null:fc, fd);
            if (path != null) new Alert(Alert.AlertType.INFORMATION, "Exported to:\n" + path).show();
        });

        ComboBox<String> statusEdit = new ComboBox<>(FXCollections.observableArrayList("present","late","absent"));
        statusEdit.setPromptText("Change status");
        Button applyStatus = new Button("Apply"); applyStatus.getStyleClass().add("btn-primary");
        applyStatus.setOnAction(e -> {
            String[] sel = table.getSelectionModel().getSelectedItem();
            if (sel != null && statusEdit.getValue() != null) {
                DatabaseManager.updateAttendanceStatus(sel[0].trim(), sel[1].trim(), sel[3].trim(), statusEdit.getValue());
                showAttendance();
            }
        });

        HBox toolbar = new HBox(10, courseFilter, dp, statusEdit, applyStatus, markAbsent, export);
        toolbar.setAlignment(Pos.CENTER_LEFT);
        panel.getChildren().addAll(toolbar, table);
        showPanel(panel);
    }

    
    @FXML public void showExcluded() {
        setActive(navExcluded);
        List<String[]> data = DatabaseManager.getExcludedStudents();
        VBox panel = new VBox(12); panel.setPadding(new Insets(24, 32, 32, 32));
        panel.getChildren().add(makeTitle("Excluded Students", data.size() + " students excluded"));
        TableView<String[]> table = new TableView<>(); table.getStyleClass().add("data-table");
        table.getColumns().addAll(rawCol("ID",0),rawCol("Name",1),rawCol("Email",2),rawCol("Year",3),rawCol("Group",4),
            rawCol("Course",6),rawCol("Justified",7),rawCol("Unjustified",8),rawCol("Reason",9));
        table.setItems(FXCollections.observableArrayList(data));
        VBox.setVgrow(table, Priority.ALWAYS);
        panel.getChildren().add(table); showPanel(panel);
    }

    @FXML public void showAlmostExcluded() {
        setActive(navAlmost);
        List<String[]> data = DatabaseManager.getAlmostExcludedStudents();
        VBox panel = new VBox(12); panel.setPadding(new Insets(24, 32, 32, 32));
        panel.getChildren().add(makeTitle("Almost Excluded", data.size() + " students at risk"));
        TableView<String[]> table = new TableView<>(); table.getStyleClass().add("data-table");
        table.getColumns().addAll(rawCol("ID",0),rawCol("Name",1),rawCol("Email",2),rawCol("Year",3),rawCol("Group",4),
            rawCol("Course",6),rawCol("Justified",7),rawCol("Unjustified",8),rawCol("Reason",9));
        table.setItems(FXCollections.observableArrayList(data));
        VBox.setVgrow(table, Priority.ALWAYS);
        panel.getChildren().add(table); showPanel(panel);
    }

   
    @FXML public void showJustifications() {
        setActive(navJustifications);
        List<String[]> data = DatabaseManager.loadJustifications();
        VBox panel = new VBox(12); panel.setPadding(new Insets(24, 32, 32, 32));
        long pending = data.stream().filter(j->j.length>=6&&j[5].trim().equalsIgnoreCase("pending")).count();
        panel.getChildren().add(makeTitle("Justifications", pending + " pending"));

        TableView<String[]> table = new TableView<>(); table.getStyleClass().add("data-table");
        table.getColumns().addAll(rawCol("ID",0),rawCol("Student",1),rawCol("Course",2),rawCol("Date",3),rawCol("Reason",4),rawCol("Status",5),rawCol("Comment",6));
        table.setItems(FXCollections.observableArrayList(data));
        VBox.setVgrow(table, Priority.ALWAYS);

        ComboBox<String> filterStatus = new ComboBox<>(FXCollections.observableArrayList("All","pending","accepted","refused"));
        filterStatus.setValue("All");
        filterStatus.setOnAction(e -> {
            String v = filterStatus.getValue();
            table.setItems(FXCollections.observableArrayList(v.equals("All") ? data :
                data.stream().filter(j->j.length>=6&&j[5].trim().equalsIgnoreCase(v)).collect(Collectors.toList())));
        });

        TextField commentField = new TextField(); commentField.setPromptText("Admin comment..."); commentField.setPrefWidth(200);
        Button acceptBtn = new Button("Accept"); acceptBtn.getStyleClass().add("btn-success");
        acceptBtn.setOnAction(e -> { String[] sel = table.getSelectionModel().getSelectedItem();
            if (sel != null) { DatabaseManager.updateJustificationStatus(sel[0].trim(),"accepted",commentField.getText()); showJustifications(); }});
        Button refuseBtn = new Button("Refuse"); refuseBtn.getStyleClass().add("btn-danger");
        refuseBtn.setOnAction(e -> { String[] sel = table.getSelectionModel().getSelectedItem();
            if (sel != null) { DatabaseManager.updateJustificationStatus(sel[0].trim(),"refused",commentField.getText()); showJustifications(); }});

        HBox toolbar = new HBox(10, lbl("Filter:","form-label"), filterStatus, commentField, acceptBtn, refuseBtn);
        toolbar.setAlignment(Pos.CENTER_LEFT);
        panel.getChildren().addAll(toolbar, table); showPanel(panel);
    }

    
    @FXML public void showTimetable() {
        setActive(navTimetable);
        List<String[]> data = DatabaseManager.loadSessions();
        VBox panel = new VBox(12); panel.setPadding(new Insets(24, 32, 32, 32));
        panel.getChildren().add(makeTitle("Timetable", data.size() + " sessions"));

        TableView<String[]> table = new TableView<>(); table.getStyleClass().add("data-table");
        table.getColumns().addAll(rawCol("Session",0),rawCol("Course",1),rawCol("Day",2),rawCol("Start",3),rawCol("End",4),rawCol("Room",5),rawCol("Year",6),rawCol("Group",7));
        table.setItems(FXCollections.observableArrayList(data));
        VBox.setVgrow(table, Priority.ALWAYS);

        Button addBtn = new Button("+ Add Session"); addBtn.getStyleClass().add("btn-primary");
        addBtn.setOnAction(e -> {
            Dialog<Void> d = new Dialog<>(); d.setTitle("Add Session");
            TextField fId=new TextField(),fCourse=new TextField(),fDay=new TextField(),fStart=new TextField(),fEnd=new TextField(),fRoom=new TextField(),fYear=new TextField(),fGroup=new TextField();
            fId.setPromptText("Session ID"); fCourse.setPromptText("Course ID"); fDay.setPromptText("Day"); fStart.setPromptText("Start"); fEnd.setPromptText("End"); fRoom.setPromptText("Room"); fYear.setPromptText("Year"); fGroup.setPromptText("Group");
            d.getDialogPane().setContent(new VBox(6,fId,fCourse,fDay,fStart,fEnd,fRoom,fYear,fGroup));
            d.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);
            d.setResultConverter(bt -> { if (bt==ButtonType.OK&&!fId.getText().isEmpty()) {
                DatabaseManager.addSession(fId.getText(),fCourse.getText(),fDay.getText(),fStart.getText(),fEnd.getText(),fRoom.getText(),fYear.getText(),fGroup.getText());
                showTimetable(); } return null; });
            d.showAndWait();
        });
        Button delBtn = new Button("Delete Selected"); delBtn.getStyleClass().add("btn-danger");
        delBtn.setOnAction(e -> { String[] sel = table.getSelectionModel().getSelectedItem();
            if (sel != null) { DatabaseManager.deleteSession(sel[0].trim()); showTimetable(); }});

        HBox toolbar = new HBox(10, addBtn, delBtn); toolbar.setAlignment(Pos.CENTER_LEFT);
        panel.getChildren().addAll(toolbar, table); showPanel(panel);
    }

   
    @FXML public void showStatistics() {
        setActive(navStatistics); refreshData();
        Map<String, Map<String, int[]>> breakdown = DatabaseManager.getAbsenceBreakdown();
        VBox panel = new VBox(16); panel.setPadding(new Insets(24, 32, 32, 32));
        panel.getChildren().add(makeTitle("Statistics", "Absence analysis"));

       
        VBox modCard = new VBox(8); modCard.getStyleClass().add("section-card");
        modCard.getChildren().add(lbl("Per-Module Breakdown", "section-title"));
        TableView<String[]> modTable = new TableView<>(); modTable.getStyleClass().add("data-table"); modTable.setPrefHeight(250);
        modTable.getColumns().addAll(rawCol("Course",0),rawCol("Total Abs.",1),rawCol("Justified",2),rawCol("Unjustified",3),rawCol("Students",4),rawCol("Exclusions",5));
        Map<String, int[]> moduleStats = new HashMap<>();
        Map<String, Set<String>> moduleStudents = new HashMap<>();
        Map<String, Integer> moduleExclusions = new HashMap<>();
        for (var entry : breakdown.entrySet()) {
            for (var ce : entry.getValue().entrySet()) {
                String cId = ce.getKey(); int[] c = ce.getValue();
                moduleStats.computeIfAbsent(cId, k->new int[]{0,0,0});
                int[] ms = moduleStats.get(cId); ms[0]+=c[0]+c[1]; ms[1]+=c[0]; ms[2]+=c[1];
                moduleStudents.computeIfAbsent(cId, k->new HashSet<>()).add(entry.getKey());
                if (c[1]>=4) moduleExclusions.merge(cId, 1, Integer::sum);
            }
        }
        List<String[]> modRows = new ArrayList<>();
        for (var e : moduleStats.entrySet()) {
            Course c = courseMap.get(e.getKey()); String name = c!=null?c.getCourseName():e.getKey();
            int[] v = e.getValue();
            modRows.add(new String[]{name,String.valueOf(v[0]),String.valueOf(v[1]),String.valueOf(v[2]),
                String.valueOf(moduleStudents.getOrDefault(e.getKey(),Collections.emptySet()).size()),
                String.valueOf(moduleExclusions.getOrDefault(e.getKey(),0))});
        }
        modTable.setItems(FXCollections.observableArrayList(modRows));
        modCard.getChildren().add(modTable);

        VBox stuCard = new VBox(8); stuCard.getStyleClass().add("section-card");
        stuCard.getChildren().add(lbl("Per-Student Summary (ranked by absences)", "section-title"));
        TableView<String[]> stuTable = new TableView<>(); stuTable.getStyleClass().add("data-table"); stuTable.setPrefHeight(300);
        stuTable.getColumns().addAll(rawCol("Name",0),rawCol("ID",1),rawCol("Year",2),rawCol("Group",3),rawCol("Total Abs.",4),rawCol("Status",5));
        List<String[]> stuRows = new ArrayList<>();
        for (Student s : allStudents) {
            Map<String, int[]> courses = breakdown.getOrDefault(s.getId(), Collections.emptyMap());
            int total = courses.values().stream().mapToInt(c->c[0]+c[1]).sum();
            int maxUnj = courses.values().stream().mapToInt(c->c[1]).max().orElse(0);
            String status = maxUnj>=4?"EXCLUDED":maxUnj==3?"ALMOST":"OK";
            stuRows.add(new String[]{s.getFullName(),s.getId(),String.valueOf(s.getYear()),s.getGroup(),String.valueOf(total),status});
        }
        stuRows.sort((a,b)->Integer.parseInt(b[4])-Integer.parseInt(a[4]));
        stuTable.setItems(FXCollections.observableArrayList(stuRows));
        stuCard.getChildren().add(stuTable);

        panel.getChildren().addAll(modCard, stuCard);
        ScrollPane sp = new ScrollPane(panel); sp.setFitToWidth(true); sp.setStyle("-fx-background-color:transparent;");
        showPanel(sp);
    }

    @FXML public void handleLogout() {
        try { MainApp.setRoot("login"); } catch (Exception e) { e.printStackTrace(); }
    }

  
    private VBox makeTitle(String title, String subtitle) {
        VBox v = new VBox(4); v.getStyleClass().add("page-header"); v.setPadding(new Insets(0,0,8,0));
        v.getChildren().addAll(lbl(title,"page-title"), lbl(subtitle,"page-subtitle"));
        return v;
    }
    private Label lbl(String text, String styleClass) { Label l = new Label(text); l.getStyleClass().add(styleClass); return l; }
    private VBox statCard(String label, String value, String valueStyle) {
        VBox card = new VBox(4); card.getStyleClass().add("stat-card"); HBox.setHgrow(card, Priority.ALWAYS);
        card.getChildren().addAll(lbl(label,"stat-card-label"), lbl(value, valueStyle));
        return card;
    }
    @SuppressWarnings("unchecked")
    private TableColumn<Student, String> strCol(String title, java.util.function.Function<Student,String> fn) {
        TableColumn<Student, String> col = new TableColumn<>(title);
        col.setCellValueFactory(d -> new SimpleStringProperty(fn.apply(d.getValue())));
        col.setPrefWidth(110); return col;
    }
    @SuppressWarnings("unchecked")
    private TableColumn<String[], String> rawCol(String title, int idx) {
        TableColumn<String[], String> col = new TableColumn<>(title);
        col.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().length > idx ? d.getValue()[idx].trim() : ""));
        col.setPrefWidth(110); return col;
    }
}
