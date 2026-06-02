package attendance.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import attendance.config.AppConfig;
import attendance.model.Student;
import attendance.model.Course;
import attendance.model.FaceHash;

import java.io.IOException;
import java.util.*;

public class RemoteService {
    private static final ObjectMapper mapper = new ObjectMapper();

    private static HttpClient getClient() {
        return new HttpClient(AppConfig.getServerUrl());
    }

    public static AuthenticationService.AuthResult login(String userId, String password) {
        try {
            Map<String, String> params = new HashMap<>();
            params.put("userId", userId);
            params.put("password", password);
            String resp = getClient().post("/api/login", params);
            JsonNode node = mapper.readTree(resp);
            if (node.has("success") && node.get("success").asBoolean()) {
                return new AuthenticationService.AuthResult(true, node.get("role").asText(), "Login successful");
            } else {
                return new AuthenticationService.AuthResult(false, null, node.has("message") ? node.get("message").asText() : "Login failed");
            }
        } catch (IOException e) {
            return new AuthenticationService.AuthResult(false, null, "Server connection error: " + e.getMessage());
        }
    }

    public static Student getStudent(String id) throws IOException {
        String resp = getClient().get("/api/student", Collections.singletonMap("id", id));
        JsonNode node = mapper.readTree(resp);
        if (node.has("error")) return null;
        
        Student s = new Student(
            node.get("id").asText(), node.get("name").asText(), node.get("email").asText(),
            node.get("group").asText(), node.get("year").asInt(), node.get("department").asText()
        );
        s.setTotalAbsences(node.get("absences").asInt());
        if (node.has("courses")) {
            for (String c : node.get("courses").asText().split(";")) {
                if (!c.trim().isEmpty()) s.addCourse(c.trim());
            }
        }
        // Note: courses might be added via separate call if needed, but dashboard fetches them separately
        return s;
    }

    public static List<String[]> getAttendance(String id) throws IOException {
        String resp = getClient().get("/api/attendance", Collections.singletonMap("id", id));
        JsonNode node = mapper.readTree(resp);
        List<String[]> list = new ArrayList<>();
        if (node.isArray()) {
            for (JsonNode r : node) {
                list.add(new String[]{
                    id, r.get("date").asText(), r.get("timeIn").asText(),
                    r.get("courseId").asText(), r.get("status").asText()
                });
            }
        }
        return list;
    }

    public static List<Course> getCourses(String group) throws IOException {
        String resp = getClient().get("/api/courses", Collections.singletonMap("group", group));
        JsonNode node = mapper.readTree(resp);
        List<Course> list = new ArrayList<>();
        if (node.isArray()) {
            for (JsonNode c : node) {
                list.add(new Course(
                    c.get("id").asText(), c.get("name").asText(), c.get("instructor").asText(),
                    c.get("schedule").asText(), c.get("room").asText(), group
                ));
            }
        }
        return list;
    }

    public static boolean checkIn(String userId, String courseId) throws IOException {
        return checkIn(userId, courseId, null);
    }

    public static boolean checkIn(String userId, String courseId, double[] liveVector) throws IOException {
        Map<String, String> params = new HashMap<>();
        params.put("userId", userId);
        params.put("courseId", courseId);
        if (liveVector != null) {
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < liveVector.length; i++) {
                if (i > 0) sb.append(",");
                sb.append(liveVector[i]);
            }
            params.put("vector", sb.toString());
        }
        String resp = getClient().post("/api/checkin", params);
        JsonNode node = mapper.readTree(resp);
        if (node.has("success") && !node.get("success").asBoolean()) {
            String errorMsg = node.has("error") ? node.get("error").asText() : "Check-in failed";
            throw new IOException(errorMsg);
        }
        return node.has("success") && node.get("success").asBoolean();
    }

    public static boolean uploadFaceVector(String id, double[] vector) {
        try {
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < vector.length; i++) {
                if (i > 0) sb.append(",");
                sb.append(vector[i]);
            }
            Map<String, String> params = new HashMap<>();
            params.put("id", id);
            params.put("vector", sb.toString());
            String resp = getClient().post("/api/face", params);
            JsonNode node = mapper.readTree(resp);
            return node.has("success") && node.get("success").asBoolean();
        } catch (IOException e) {
            System.err.println("[RemoteService] uploadFaceVector failed: " + e.getMessage());
            return false;
        }
    }

    public static FaceHash getFaceVector(String id) throws IOException {
        String resp = getClient().get("/api/face", Collections.singletonMap("id", id));
        JsonNode node = mapper.readTree(resp);
        if (node.has("error")) return null;
        
        JsonNode vecNode = node.get("vector");
        if (vecNode.isArray()) {
            double[] vec = new double[vecNode.size()];
            for (int i = 0; i < vecNode.size(); i++) vec[i] = vecNode.get(i).asDouble();
            return new FaceHash(vec);
        }
        return null;
    }
    
    public static void submitJustification(String studentId, String courseId, String date, String reason) throws IOException {
        Map<String, String> params = new HashMap<>();
        params.put("studentId", studentId);
        params.put("courseId", courseId);
        params.put("date", date);
        params.put("reason", reason);
        getClient().post("/api/justification", params);
    }
}
