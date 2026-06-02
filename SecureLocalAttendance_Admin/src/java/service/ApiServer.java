package attendance.service;

import attendance.data.DatabaseManager;
import attendance.model.Student;
import attendance.model.Course;
import com.sun.net.httpserver.HttpServer;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpExchange;

import java.io.*;
import java.net.InetSocketAddress;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

public class ApiServer {
    private HttpServer server;
    private static final int PORT = 7777;

    public void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress(PORT), 0);
        server.createContext("/api/login", new LoginHandler());
        server.createContext("/api/student", new StudentHandler());
        server.createContext("/api/attendance", new AttendanceHandler());
        server.createContext("/api/checkin", new CheckinHandler());
        server.createContext("/api/justification", new JustificationHandler());
        server.createContext("/api/courses", new CoursesHandler());
        server.createContext("/api/face", new FaceHandler());
        server.setExecutor(null);
        server.start();
        System.out.println("API Server started on port " + PORT);
    }

    public void stop() {
        if (server != null)
            server.stop(0);
    }

    public static String getLocalIp() {
        try {
            Enumeration<NetworkInterface> nets = NetworkInterface.getNetworkInterfaces();
            while (nets.hasMoreElements()) {
                NetworkInterface ni = nets.nextElement();
                if (ni.isLoopback() || !ni.isUp())
                    continue;
                var addrs = ni.getInetAddresses();
                while (addrs.hasMoreElements()) {
                    InetAddress addr = addrs.nextElement();
                    if (addr instanceof java.net.Inet4Address)
                        return addr.getHostAddress();
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        return "127.0.0.1";
    }

    public static int getPort() {
        return PORT;
    }

    private void sendJson(HttpExchange ex, int code, String json) throws IOException {
        ex.getResponseHeaders().set("Content-Type", "application/json");
        ex.getResponseHeaders().set("Access-Control-Allow-Origin", "*");
        byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
        ex.sendResponseHeaders(code, bytes.length);
        ex.getResponseBody().write(bytes);
        ex.getResponseBody().close();
    }

    private Map<String, String> parseBody(HttpExchange ex) throws IOException {
        String body = new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        Map<String, String> params = new HashMap<>();
        if (body.isEmpty())
            return params;
        for (String pair : body.split("&")) {
            String[] kv = pair.split("=", 2);
            params.put(java.net.URLDecoder.decode(kv[0], "UTF-8"),
                    kv.length > 1 ? java.net.URLDecoder.decode(kv[1], "UTF-8") : "");
        }
        return params;
    }

    private Map<String, String> parseQuery(String query) {
        Map<String, String> params = new HashMap<>();
        if (query == null || query.isEmpty())
            return params;
        for (String pair : query.split("&")) {
            String[] kv = pair.split("=", 2);
            try {
                params.put(java.net.URLDecoder.decode(kv[0], "UTF-8"),
                        kv.length > 1 ? java.net.URLDecoder.decode(kv[1], "UTF-8") : "");
            } catch (Exception e) {
                /* skip */ }
        }
        return params;
    }

    class LoginHandler implements HttpHandler {
        public void handle(HttpExchange ex) throws IOException {
            if (!"POST".equals(ex.getRequestMethod())) {
                sendJson(ex, 405, "{\"error\":\"Method not allowed\"}");
                return;
            }
            Map<String, String> p = parseBody(ex);
            String userId = p.getOrDefault("userId", "");
            String password = p.getOrDefault("password", "");
            AuthenticationService.AuthResult result = AuthenticationService.login(userId, password);
            if (result.success) {
                Student s = DatabaseManager.getStudentById(userId, DatabaseManager.STUDENTS_CSV);
                String name = s != null ? s.getFullName() : userId;
                sendJson(ex, 200, "{\"success\":true,\"role\":\"" + result.role + "\",\"name\":\"" + name + "\"}");
            } else {
                sendJson(ex, 401, "{\"success\":false,\"message\":\"" + result.message + "\"}");
            }
        }
    }

    class StudentHandler implements HttpHandler {
        public void handle(HttpExchange ex) throws IOException {
            Map<String, String> q = parseQuery(ex.getRequestURI().getQuery());
            String id = q.getOrDefault("id", "");
            Student s = DatabaseManager.getStudentById(id, DatabaseManager.STUDENTS_CSV);
            if (s == null) {
                sendJson(ex, 404, "{\"error\":\"Student not found\"}");
                return;
            }
            String json = "{\"id\":\"" + s.getId() + "\",\"name\":\"" + s.getFullName() +
                    "\",\"email\":\"" + s.getEmail() + "\",\"department\":\"" + s.getDepartment() +
                    "\",\"group\":\"" + s.getGroup() + "\",\"year\":" + s.getYear() +
                    ",\"absences\":" + s.getTotalAbsences() +
                    ",\"courses\":\"" + String.join(";", s.getEnrolledCourses()) + "\"}";
            sendJson(ex, 200, json);
        }
    }

    class AttendanceHandler implements HttpHandler {
        public void handle(HttpExchange ex) throws IOException {
            Map<String, String> q = parseQuery(ex.getRequestURI().getQuery());
            String id = q.getOrDefault("id", "");
            List<String[]> records = DatabaseManager.loadAttendanceByUser(id);
            StringBuilder sb = new StringBuilder("[");
            for (int i = 0; i < records.size(); i++) {
                String[] r = records.get(i);
                if (i > 0)
                    sb.append(",");
                sb.append("{\"date\":\"").append(r[1].trim())
                        .append("\",\"timeIn\":\"").append(r.length > 2 ? r[2].trim() : "")
                        .append("\",\"courseId\":\"").append(r[3].trim())
                        .append("\",\"status\":\"").append(r.length > 4 ? r[4].trim() : "").append("\"}");
            }
            sb.append("]");
            sendJson(ex, 200, sb.toString());
        }
    }

    // === POST /api/checkin body: userId=X&courseId=Y[&vector=v1,v2,...] ===
    class CheckinHandler implements HttpHandler {
        public void handle(HttpExchange ex) throws IOException {
            if (!"POST".equals(ex.getRequestMethod())) {
                sendJson(ex, 405, "{\"error\":\"Method not allowed\"}");
                return;
            }
            Map<String, String> p = parseBody(ex);
            String userId = p.getOrDefault("userId", "");
            String courseId = p.getOrDefault("courseId", "");
            String vecStr = p.getOrDefault("vector", "");

            // If face vector is provided, perform face verification on the server!
            if (!vecStr.isEmpty()) {
                try {
                    String[] parts = vecStr.split(",");
                    double[] liveVector = new double[parts.length];
                    for (int i = 0; i < parts.length; i++) {
                        liveVector[i] = Double.parseDouble(parts[i]);
                    }
                    attendance.model.FaceHash liveHash = new attendance.model.FaceHash(liveVector);
                    attendance.model.FaceHash storedHash = attendance.security.FaceEnrollmentService
                            .loadFaceHash(userId);
                    if (storedHash == null) {
                        sendJson(ex, 400, "{\"success\":false,\"error\":\"No face enrolled on the server.\"}");
                        return;
                    }
                    double similarity = storedHash.compare(liveHash);
                    if (similarity < 0.85) { // SIMILARITY_THRESHOLD
                        sendJson(ex, 403, "{\"success\":false,\"error\":\"Face verification failed. Similarity: "
                                + String.format("%.0f%%", similarity * 100) + "\"}");
                        return;
                    }
                } catch (Exception e) {
                    sendJson(ex, 500,
                            "{\"success\":false,\"error\":\"Face recognition error: " + e.getMessage() + "\"}");
                    return;
                }
            }

            String date = LocalDate.now().toString();
            String time = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"));
            if (DatabaseManager.hasAttendanceRecord(userId, date, courseId)) {
                sendJson(ex, 409, "{\"success\":false,\"error\":\"Already checked in for this course today\"}");
                return;
            }
            DatabaseManager.logAttendance(userId, date, time, courseId, "present");
            sendJson(ex, 200, "{\"success\":true,\"message\":\"Checked in at " + time + "\"}");
        }
    }

    // === POST /api/justification body: studentId=X&courseId=Y&date=Z&reason=W ===
    class JustificationHandler implements HttpHandler {
        public void handle(HttpExchange ex) throws IOException {
            if (!"POST".equals(ex.getRequestMethod())) {
                sendJson(ex, 405, "{\"error\":\"Method not allowed\"}");
                return;
            }
            Map<String, String> p = parseBody(ex);
            String studentId = p.getOrDefault("studentId", "");
            String courseId = p.getOrDefault("courseId", "");
            String date = p.getOrDefault("date", "");
            String reason = p.getOrDefault("reason", "");
            String justId = "J" + System.currentTimeMillis();
            String submitted = LocalDate.now().toString();
            DatabaseManager.addJustification(justId, studentId, courseId, date, reason, "pending", "", submitted);
            sendJson(ex, 200, "{\"success\":true,\"justificationId\":\"" + justId + "\"}");
        }
    }

    // === GET /api/courses?group=X ===
    class CoursesHandler implements HttpHandler {
        public void handle(HttpExchange ex) throws IOException {
            Map<String, String> q = parseQuery(ex.getRequestURI().getQuery());
            String group = q.getOrDefault("group", "");
            List<Course> courses = DatabaseManager.loadCourses(DatabaseManager.COURSES_CSV);
            StringBuilder sb = new StringBuilder("[");
            int count = 0;
            for (Course c : courses) {
                if (!group.isEmpty() && !c.getTargetGroup().equalsIgnoreCase(group))
                    continue;
                if (count > 0)
                    sb.append(",");
                sb.append("{\"id\":\"").append(c.getCourseCode())
                        .append("\",\"name\":\"").append(c.getCourseName())
                        .append("\",\"instructor\":\"").append(c.getInstructorName())
                        .append("\",\"room\":\"").append(c.getRoom())
                        .append("\",\"schedule\":\"").append(c.getRawSchedule()).append("\"}");
                count++;
            }
            sb.append("]");
            sendJson(ex, 200, sb.toString());
        }
    }

    class FaceHandler implements HttpHandler {
        public void handle(HttpExchange ex) throws IOException {
            if ("POST".equals(ex.getRequestMethod())) {
                try {
                    Map<String, String> p = parseBody(ex);
                    String id = p.getOrDefault("id", "");
                    String vecStr = p.getOrDefault("vector", "");
                    if (id.isEmpty() || vecStr.isEmpty()) {
                        sendJson(ex, 400, "{\"success\":false,\"error\":\"Missing parameters\"}");
                        return;
                    }
                    String[] parts = vecStr.split(",");
                    double[] vector = new double[parts.length];
                    for (int i = 0; i < parts.length; i++) {
                        vector[i] = Double.parseDouble(parts[i]);
                    }
                    attendance.security.FaceEnrollmentService.saveFaceHash(id, vector);
                    sendJson(ex, 200, "{\"success\":true,\"message\":\"Face vector uploaded successfully\"}");
                } catch (Exception e) {
                    sendJson(ex, 500, "{\"success\":false,\"error\":\"" + e.getMessage() + "\"}");
                }
            } else if ("GET".equals(ex.getRequestMethod())) {
                Map<String, String> q = parseQuery(ex.getRequestURI().getQuery());
                String id = q.getOrDefault("id", "");
                attendance.model.FaceHash hash = attendance.security.FaceEnrollmentService.loadFaceHash(id);
                if (hash == null) {
                    sendJson(ex, 404, "{\"error\":\"Face data not found\"}");
                    return;
                }

                double[] vector = hash.getFeatureVector();
                StringBuilder sb = new StringBuilder("[");
                for (int i = 0; i < vector.length; i++) {
                    if (i > 0)
                        sb.append(",");
                    sb.append(vector[i]);
                }
                sb.append("]");
                sendJson(ex, 200, "{\"id\":\"" + id + "\",\"vector\":" + sb.toString() + "}");
            } else {
                sendJson(ex, 405, "{\"error\":\"Method not allowed\"}");
            }
        }
    }
}
