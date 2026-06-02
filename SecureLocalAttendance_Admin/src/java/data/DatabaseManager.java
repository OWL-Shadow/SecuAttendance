package attendance.data;

import attendance.model.Student;
import attendance.model.Course;

import com.opencsv.CSVReader;
import com.opencsv.CSVWriter;
import com.opencsv.exceptions.CsvException;

import java.io.*;
import java.util.*;
import java.util.stream.Collectors;

public class DatabaseManager {
    public static final String DATA_DIR = findDataDir();
    public static final String STUDENTS_CSV = DATA_DIR + File.separator + "students.csv";
    public static final String ADMIN_CSV = DATA_DIR + File.separator + "admin.csv";
    public static final String ATTENDANCE_CSV = DATA_DIR + File.separator + "attendance.csv";
    public static final String PASSWORDS_CSV = DATA_DIR + File.separator + "passwords.csv";
    public static final String COURSES_CSV = DATA_DIR + File.separator + "courses.csv";
    public static final String SESSIONS_CSV = DATA_DIR + File.separator + "sessions.csv";
    public static final String JUSTIFICATIONS_CSV = DATA_DIR + File.separator + "justifications.csv";
    public static final String ROOMS_CSV = DATA_DIR + File.separator + "rooms.csv";
    public static final String TEACHERS_CSV = DATA_DIR + File.separator + "teachers.csv";

    private static final String STUDENTS_FILE = DATA_DIR + File.separator + "students.dat";

    private static String findDataDir() {
        String userDir = System.getProperty("user.dir");

        File d1 = new File(userDir, "data");
        if (d1.exists() && d1.isDirectory())
            return d1.getAbsolutePath();

        File d2 = new File(userDir, "SecureLocalAttendance" + File.separator + "data");
        if (d2.exists() && d2.isDirectory())
            return d2.getAbsolutePath();

        File fallback = new File(userDir, "data");
        if (!fallback.exists())
            fallback.mkdirs();
        return fallback.getAbsolutePath();
    }

    private static final int EXCLUSION_THRESHOLD = 4;
    private static final int ALMOST_EXCLUSION_THRESHOLD = 3;

    public DatabaseManager() {

    }

    public void saveStudents(List<Student> students) throws IOException {
        try (ObjectOutputStream oos = new ObjectOutputStream(new FileOutputStream(STUDENTS_FILE))) {
            oos.writeObject(students);
        }
    }

    @SuppressWarnings("unchecked")
    public List<Student> loadStudents() throws IOException, ClassNotFoundException {
        File file = new File(STUDENTS_FILE);
        if (!file.exists())
            return new ArrayList<>();
        try (ObjectInputStream ois = new ObjectInputStream(new FileInputStream(file))) {
            return (List<Student>) ois.readObject();
        }
    }

    public static boolean validateId(String userId, String filePath) {
        try (BufferedReader reader = new BufferedReader(new FileReader(filePath))) {
            String line;
            boolean isFirstLine = true;
            while ((line = reader.readLine()) != null) {
                if (isFirstLine) {
                    isFirstLine = false;
                    continue;
                }
                if (line.trim().isEmpty())
                    continue;
                String[] parts = line.split(",");
                if (parts[0].trim().equalsIgnoreCase(userId))
                    return true;
            }
        } catch (IOException e) {
            System.err.println("Error reading file: " + e.getMessage());
        }
        return false;
    }

    public static Student getStudentById(String userId, String filePath) {
        try (BufferedReader reader = new BufferedReader(new FileReader(filePath))) {
            String line;
            boolean isFirstLine = true;
            while ((line = reader.readLine()) != null) {
                if (isFirstLine) {
                    isFirstLine = false;
                    continue;
                }
                if (line.trim().isEmpty())
                    continue;
                String[] parts = line.split(",");
                String userIdFromFile = parts[0].trim();
                if (userIdFromFile.equalsIgnoreCase(userId)) {
                    Student s = new Student(
                            parts[0].trim(), parts[1].trim(), parts[2].trim(),
                            parts[4].trim(), Integer.parseInt(parts[5].trim()), parts[3].trim());
                    s.setTotalAbsences(Integer.parseInt(parts[6].trim()));
                    if (parts.length >= 8) {
                        for (String courseId : parts[7].trim().split(";")) {
                            if (!courseId.isEmpty())
                                s.addCourse(courseId);
                        }
                    }
                    return s;
                }
            }
        } catch (Exception e) {
            System.err.println("Error parsing student: " + e.getMessage());
        }
        return null;
    }

    public static List<Student> loadAllStudentsFromCSV() {
        String filePath = STUDENTS_CSV;
        List<Student> students = new ArrayList<>();
        File file = new File(filePath);
        if (!file.exists())
            return students;
        try (BufferedReader reader = new BufferedReader(new FileReader(file))) {
            String line;
            boolean isFirstLine = true;
            while ((line = reader.readLine()) != null) {
                if (isFirstLine) {
                    isFirstLine = false;
                    continue;
                }
                if (line.trim().isEmpty())
                    continue;
                String[] parts = line.split(",");
                if (parts.length >= 7) {
                    Student s = new Student(
                            parts[0].trim(), parts[1].trim(), parts[2].trim(),
                            parts[4].trim(), Integer.parseInt(parts[5].trim()), parts[3].trim());
                    s.setTotalAbsences(Integer.parseInt(parts[6].trim()));
                    if (parts.length >= 8) {
                        for (String courseId : parts[7].trim().split(";")) {
                            if (!courseId.isEmpty())
                                s.addCourse(courseId);
                        }
                    }
                    students.add(s);
                }
            }
        } catch (Exception e) {
            System.err.println("Error parsing students: " + e.getMessage());
        }
        return students;
    }

    public static void addStudent(String userId, String fullName, String email, String department, String groupName,
            int year) {
        String filePath = STUDENTS_CSV;
        String courses = "";
        if (groupName.startsWith("Cyber"))
            courses = "CS201;CS202;CS203;CS204";
        else if (groupName.startsWith("Net"))
            courses = "NS301;NS302;NS303;NS304;NS305;NS306";
        try (FileWriter fw = new FileWriter(filePath, true);
                PrintWriter out = new PrintWriter(new BufferedWriter(fw))) {
            out.println(userId + "," + fullName + "," + email + "," + department + "," + groupName + "," + year + ",0,"
                    + courses);
        } catch (IOException e) {
            System.err.println("Error adding student: " + e.getMessage());
        }
    }

    public static void deleteStudent(String userId) {
        rewriteCSVWithoutId(STUDENTS_CSV, userId);
    }

    public static List<Course> loadCourses(String filePath) {
        List<Course> courses = new ArrayList<>();
        try (BufferedReader reader = new BufferedReader(new FileReader(filePath))) {
            String line;
            boolean isFirstLine = true;
            while ((line = reader.readLine()) != null) {
                if (isFirstLine) {
                    isFirstLine = false;
                    continue;
                }
                if (line.trim().isEmpty())
                    continue;
                String[] parts = line.split(",");
                if (parts.length >= 6) {
                    courses.add(new Course(parts[0].trim(), parts[1].trim(), parts[2].trim(),
                            parts[3].trim(), parts[4].trim(), parts[5].trim()));
                }
            }
        } catch (IOException e) {
            System.err.println("Error reading courses file: " + e.getMessage());
        }
        return courses;
    }

    public static void addCourse(String courseId, String courseName, String instructor, String schedule, String room,
            String targetGroup) {
        String filePath = COURSES_CSV;
        try (FileWriter fw = new FileWriter(filePath, true);
                PrintWriter out = new PrintWriter(new BufferedWriter(fw))) {
            out.println(
                    courseId + "," + courseName + "," + instructor + "," + schedule + "," + room + "," + targetGroup);
        } catch (IOException e) {
            System.err.println("Error adding course: " + e.getMessage());
        }
    }

    public static void logAttendance(String userId, String date, String timeIn, String courseId, String status) {
        logAttendance(userId, date, timeIn, courseId, status, "");
    }

    public static void logAttendance(String userId, String date, String timeIn, String courseId, String status,
            String ipAddress) {
        String filePath = ATTENDANCE_CSV;
        File file = new File(filePath);
        boolean exists = file.exists();
        try (FileWriter fw = new FileWriter(file, true);
                PrintWriter out = new PrintWriter(new BufferedWriter(fw))) {
            if (!exists)
                out.println("userId,date,timeIn,courseId,status,ipAddress");
            out.println(userId + "," + date + "," + timeIn + "," + courseId + "," + status + "," + ipAddress);
        } catch (IOException e) {
            System.err.println("Error writing to attendance file: " + e.getMessage());
        }
    }

    public static List<String[]> loadAllAttendance() {
        String filePath = ATTENDANCE_CSV;
        List<String[]> records = new ArrayList<>();
        File file = new File(filePath);
        if (!file.exists())
            return records;
        try (BufferedReader reader = new BufferedReader(new FileReader(file))) {
            String line;
            boolean isFirstLine = true;
            while ((line = reader.readLine()) != null) {
                if (isFirstLine) {
                    isFirstLine = false;
                    continue;
                }
                if (line.trim().isEmpty())
                    continue;
                String[] parts = line.split(",");
                if (parts.length >= 5)
                    records.add(parts);
            }
        } catch (IOException e) {
            System.err.println("Error reading attendance file: " + e.getMessage());
        }
        return records;
    }

    public static List<String[]> loadAttendanceByUser(String userId) {
        String filePath = ATTENDANCE_CSV;
        List<String[]> records = new ArrayList<>();
        File file = new File(filePath);
        if (!file.exists())
            return records;
        try (BufferedReader reader = new BufferedReader(new FileReader(file))) {
            String line;
            boolean isFirstLine = true;
            while ((line = reader.readLine()) != null) {
                if (isFirstLine) {
                    isFirstLine = false;
                    continue;
                }
                if (line.trim().isEmpty())
                    continue;
                String[] parts = line.split(",");
                if (parts.length >= 4 && parts[0].trim().equalsIgnoreCase(userId))
                    records.add(parts);
            }
        } catch (IOException e) {
            System.err.println("Error reading attendance file: " + e.getMessage());
        }
        return records;
    }

    public static boolean hasAttendanceRecord(String userId, String date, String courseId) {
        String filePath = ATTENDANCE_CSV;

        File file = new File(filePath);
        if (!file.exists())
            return false;
        try (BufferedReader reader = new BufferedReader(new FileReader(file))) {
            String line;
            boolean isFirstLine = true;
            while ((line = reader.readLine()) != null) {
                if (isFirstLine) {
                    isFirstLine = false;
                    continue;
                }
                if (line.trim().isEmpty())
                    continue;
                String[] parts = line.split(",");
                if (parts.length >= 4 &&
                        parts[0].trim().equalsIgnoreCase(userId) &&
                        parts[1].trim().equals(date) &&
                        parts[3].trim().equalsIgnoreCase(courseId))
                    return true;
            }
        } catch (IOException e) {
            System.err.println("Error reading attendance file: " + e.getMessage());
        }
        return false;
    }

    public static void updateAttendanceStatus(String userId, String date, String courseId, String newStatus) {
        String filePath = ATTENDANCE_CSV;
        List<String> lines = readAllLines(filePath);
        try (PrintWriter out = new PrintWriter(new FileWriter(filePath))) {
            for (int i = 0; i < lines.size(); i++) {
                if (i == 0) {
                    out.println(lines.get(i));
                    continue;
                }
                String[] parts = lines.get(i).split(",", -1);
                if (parts.length >= 5 &&
                        parts[0].trim().equalsIgnoreCase(userId) &&
                        parts[1].trim().equals(date) &&
                        parts[3].trim().equalsIgnoreCase(courseId)) {
                    // Preserve ipAddress (parts[5]) — previously this column was silently dropped
                    String ipAddress = parts.length >= 6 ? parts[5] : "";
                    out.println(parts[0] + "," + parts[1] + "," + parts[2] + "," +
                                parts[3] + "," + newStatus + "," + ipAddress);
                } else {
                    out.println(lines.get(i));
                }
            }
        } catch (IOException e) {
            System.err.println("Error updating attendance: " + e.getMessage());
        }
    }

    public static void markAbsentsForSession(String date, String courseId, List<String> absentStudentIds) {
        for (String studentId : absentStudentIds) {
            if (!hasAttendanceRecord(studentId, date, courseId)) {
                logAttendance(studentId, date, "", courseId, "absent");
            }
        }
    }

    public static String exportAttendanceCSV(String filterCourse, String filterDate) {
        File reportDir = new File(DATA_DIR, "reports");
        if (!reportDir.exists())
            reportDir.mkdirs();
        String fileName = new File(reportDir, "attendance_export_" + System.currentTimeMillis() + ".csv")
                .getAbsolutePath();
        List<String[]> all = loadAllAttendance();
        try (PrintWriter out = new PrintWriter(new FileWriter(fileName))) {
            out.println("userId,date,timeIn,courseId,status");
            for (String[] row : all) {
                boolean matchCourse = filterCourse == null || filterCourse.isEmpty()
                        || row[3].trim().equalsIgnoreCase(filterCourse);
                boolean matchDate = filterDate == null || filterDate.isEmpty() || row[1].trim().equals(filterDate);
                if (matchCourse && matchDate) {
                    out.println(String.join(",", row));
                }
            }
        } catch (IOException e) {
            System.err.println("Error exporting: " + e.getMessage());
            return null;
        }
        return fileName;
    }

    public static List<String[]> loadJustifications() {
        return loadGenericCSV("justifications.csv");
    }

    public static void addJustification(String id, String studentId, String courseId, String date,
            String reason, String status, String adminComment, String submittedDate) {
        String filePath = JUSTIFICATIONS_CSV;
        File file = new File(filePath);
        boolean exists = file.exists();
        // Use CSVWriter so that free-text fields (reason, adminComment) containing
        // commas or quotes are properly quoted — plain string concatenation breaks parsing.
        try (CSVWriter writer = new CSVWriter(new FileWriter(file, true))) {
            if (!exists) {
                writer.writeNext(new String[]{"id","studentId","courseId","date","reason","status","adminComment","submittedDate"});
            }
            writer.writeNext(new String[]{id, studentId, courseId, date, reason, status, adminComment, submittedDate});
        } catch (IOException e) {
            System.err.println("Error adding justification: " + e.getMessage());
        }
    }

    public static void updateJustificationStatus(String justId, String newStatus, String adminComment) {
        String filePath = JUSTIFICATIONS_CSV;
        File file = new File(filePath);
        if (!file.exists()) return;

        List<String[]> allRows;
        try (CSVReader reader = new CSVReader(new FileReader(file))) {
            allRows = reader.readAll();
        } catch (IOException | CsvException e) {
            System.err.println("Error reading justifications for update: " + e.getMessage());
            return;
        }

        // Write back, replacing status and adminComment on the matching row.
        // CSVWriter handles quoting so commas in reason/adminComment are preserved.
        try (CSVWriter writer = new CSVWriter(new FileWriter(file, false))) {
            for (int i = 0; i < allRows.size(); i++) {
                String[] parts = allRows.get(i);
                if (i > 0 && parts.length >= 8 && parts[0].trim().equals(justId)) {
                    writer.writeNext(new String[]{
                        parts[0], parts[1], parts[2], parts[3],
                        parts[4], newStatus, adminComment, parts[7]
                    });
                } else {
                    writer.writeNext(parts);
                }
            }
        } catch (IOException e) {
            System.err.println("Error updating justification: " + e.getMessage());
        }
    }

    public static List<String[]> loadSessions() {
        return loadGenericCSV("sessions.csv");
    }

    public static void addSession(String sessionId, String courseId, String day, String start, String end, String room,
            String year, String group) {
        String filePath = SESSIONS_CSV;
        File file = new File(filePath);
        boolean exists = file.exists();
        try (FileWriter fw = new FileWriter(file, true);
                PrintWriter out = new PrintWriter(new BufferedWriter(fw))) {
            if (!exists)
                out.println("sessionId,courseId,dayOfWeek,startTime,endTime,room,year,group");
            out.println(sessionId + "," + courseId + "," + day + "," + start + "," + end + "," + room + "," + year + ","
                    + group);
        } catch (IOException e) {
            System.err.println("Error adding session: " + e.getMessage());
        }
    }

    public static void deleteSession(String sessionId) {
        rewriteCSVWithoutId(SESSIONS_CSV, sessionId);
    }

    public static List<String[]> loadRooms() {
        return loadGenericCSV("rooms.csv");
    }

    public static void addRoom(String roomId, String roomName, String capacity) {
        String filePath = ROOMS_CSV;
        File file = new File(filePath);
        boolean exists = file.exists();
        try (FileWriter fw = new FileWriter(file, true);
                PrintWriter out = new PrintWriter(new BufferedWriter(fw))) {
            if (!exists)
                out.println("roomId,roomName,capacity");
            out.println(roomId + "," + roomName + "," + capacity);
        } catch (IOException e) {
            System.err.println("Error adding room: " + e.getMessage());
        }
    }

    public static List<String[]> loadTeachers() {
        return loadGenericCSV("teachers.csv");
    }

    public static void addTeacher(String teacherId, String teacherName, String email) {
        String filePath = TEACHERS_CSV;
        File file = new File(filePath);
        boolean exists = file.exists();
        try (FileWriter fw = new FileWriter(file, true);
                PrintWriter out = new PrintWriter(new BufferedWriter(fw))) {
            if (!exists)
                out.println("teacherId,teacherName,email");
            out.println(teacherId + "," + teacherName + "," + email);
        } catch (IOException e) {
            System.err.println("Error adding teacher: " + e.getMessage());
        }
    }

    public static String getPasswordHash(String userId) {
        String filePath = PASSWORDS_CSV;
        File file = new File(filePath);
        if (!file.exists())
            return null;
        try (BufferedReader reader = new BufferedReader(new FileReader(file))) {
            String line;
            boolean isFirstLine = true;
            while ((line = reader.readLine()) != null) {
                if (isFirstLine) {
                    isFirstLine = false;
                    continue;
                }
                if (line.trim().isEmpty())
                    continue;
                String[] parts = line.split(",");
                if (parts.length >= 2 && parts[0].trim().equalsIgnoreCase(userId))
                    return parts[1].trim();
            }
        } catch (IOException e) {
            System.err.println("Error reading passwords file: " + e.getMessage());
        }
        return null;
    }

    public static void savePasswordHash(String userId, String hash) {
        String filePath = PASSWORDS_CSV;
        File file = new File(filePath);
        boolean exists = file.exists();
        try (FileWriter fw = new FileWriter(file, true);
                PrintWriter out = new PrintWriter(new BufferedWriter(fw))) {
            if (!exists)
                out.println("userId,passwordHash");
            out.println(userId + "," + hash);
        } catch (IOException e) {
            System.err.println("Error writing to passwords file: " + e.getMessage());
        }
    }

    public static Map<String, Map<String, int[]>> getAbsenceBreakdown() {
        List<String[]> attendance = loadAllAttendance();
        List<String[]> justifications = loadJustifications();

        Set<String> acceptedJustKeys = new HashSet<>();
        for (String[] j : justifications) {
            if (j.length >= 6 && j[5].trim().equalsIgnoreCase("accepted")) {
                acceptedJustKeys.add(j[1].trim() + "|" + j[2].trim() + "|" + j[3].trim());
            }
        }

        Map<String, Map<String, int[]>> breakdown = new HashMap<>();
        for (String[] row : attendance) {
            if (row.length < 5)
                continue;
            String studentId = row[0].trim();
            String date = row[1].trim();
            String courseId = row[3].trim();
            String status = row[4].trim();

            if (status.equalsIgnoreCase("absent") || status.equalsIgnoreCase("late")) {
                breakdown.computeIfAbsent(studentId, k -> new HashMap<>());
                int[] counts = breakdown.get(studentId).computeIfAbsent(courseId, k -> new int[] { 0, 0 });
                String justKey = studentId + "|" + courseId + "|" + date;
                if (acceptedJustKeys.contains(justKey)) {
                    counts[0]++; // justified
                } else {
                    counts[1]++; // unjustified
                }
            }
        }
        return breakdown;
    }

    public static List<String[]> getExcludedStudents() {
        return getStudentsAtThreshold(EXCLUSION_THRESHOLD, true);
    }

    public static List<String[]> getAlmostExcludedStudents() {
        return getStudentsAtThreshold(ALMOST_EXCLUSION_THRESHOLD, false);
    }

    private static List<String[]> getStudentsAtThreshold(int threshold, boolean atOrAbove) {
        Map<String, Map<String, int[]>> breakdown = getAbsenceBreakdown();
        List<Student> allStudents = loadAllStudentsFromCSV();
        Map<String, Student> studentMap = allStudents.stream()
                .collect(Collectors.toMap(Student::getId, s -> s, (a, b) -> a));
        List<Course> allCourses = loadCourses(DATA_DIR + File.separator + "courses.csv");
        Map<String, Course> courseMap = allCourses.stream()
                .collect(Collectors.toMap(Course::getCourseCode, c -> c, (a, b) -> a));

        List<String[]> results = new ArrayList<>();
        for (Map.Entry<String, Map<String, int[]>> entry : breakdown.entrySet()) {
            String studentId = entry.getKey();
            Student student = studentMap.get(studentId);
            if (student == null)
                continue;
            for (Map.Entry<String, int[]> courseEntry : entry.getValue().entrySet()) {
                String courseId = courseEntry.getKey();
                int[] counts = courseEntry.getValue();
                int unjustified = counts[1];
                boolean match = atOrAbove ? (unjustified >= threshold) : (unjustified == threshold);
                if (match) {
                    Course course = courseMap.get(courseId);
                    String courseName = course != null ? course.getCourseName() : courseId;
                    String reason = atOrAbove ? "Exceeded " + threshold + " unjustified absences"
                            : "One absence away from exclusion";
                    results.add(new String[] {
                            studentId, student.getFullName(), student.getEmail(),
                            String.valueOf(student.getYear()), student.getGroup(),
                            courseId, courseName,
                            String.valueOf(counts[0]), String.valueOf(counts[1]), reason
                    });
                }
            }
        }
        return results;
    }

    private static List<String[]> loadGenericCSV(String fileName) {
        String filePath = DATA_DIR + File.separator + fileName;
        List<String[]> records = new ArrayList<>();
        File file = new File(filePath);
        if (!file.exists())
            return records;
        // Use CSVReader so that quoted fields containing commas (e.g. justification
        // reasons like "Hospital visit, fever") are parsed as a single field.
        try (CSVReader reader = new CSVReader(new FileReader(file))) {
            List<String[]> all = reader.readAll();
            for (int i = 1; i < all.size(); i++) { // skip header row
                String[] row = all.get(i);
                if (row.length == 0 || (row.length == 1 && row[0].isBlank()))
                    continue;
                records.add(row);
            }
        } catch (IOException | CsvException e) {
            System.err.println("Error reading " + fileName + ": " + e.getMessage());
        }
        return records;
    }

    private static List<String> readAllLines(String filePath) {
        List<String> lines = new ArrayList<>();
        try (BufferedReader reader = new BufferedReader(new FileReader(filePath))) {
            String line;
            while ((line = reader.readLine()) != null) {
                lines.add(line);
            }
        } catch (IOException e) {
            System.err.println("Error reading file: " + e.getMessage());
        }
        return lines;
    }

    private static void rewriteCSVWithoutId(String filePath, String idToRemove) {
        List<String> lines = readAllLines(filePath);
        try (PrintWriter out = new PrintWriter(new FileWriter(filePath))) {
            for (int i = 0; i < lines.size(); i++) {
                if (i == 0) {
                    out.println(lines.get(i));
                    continue;
                }
                String[] parts = lines.get(i).split(",");
                if (!parts[0].trim().equalsIgnoreCase(idToRemove)) {
                    out.println(lines.get(i));
                }
            }
        } catch (IOException e) {
            System.err.println("Error rewriting file: " + e.getMessage());
        }
    }
}
