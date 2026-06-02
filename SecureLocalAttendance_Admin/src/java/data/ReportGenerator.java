package attendance.data;

import attendance.AttendanceRecord;
import attendance.AttendanceSession;
import com.opencsv.CSVWriter;

import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.time.format.DateTimeFormatter;

public class ReportGenerator {
    private static final String REPORT_DIR = DatabaseManager.DATA_DIR + File.separator + "reports";

    public ReportGenerator() {
        File directory = new File(REPORT_DIR);
        if (!directory.exists()) {
            directory.mkdirs();
        }
    }


    public String exportSessionToCSV(AttendanceSession session) throws IOException {
        String fileName = REPORT_DIR + File.separator + "attendance_" + session.getSessionDate().toString() + "_" + session.getCourseId() + ".csv";
        
        try (CSVWriter writer = new CSVWriter(new FileWriter(fileName))) {
            // Write Header
            writer.writeNext(new String[]{"Session:", session.getCourseId() + "-" + session.getSessionDate()});
            writer.writeNext(new String[]{"Student ID", "Check-in Time", "Match Score", "IP Address", "Status"});

            DateTimeFormatter timeFormatter = DateTimeFormatter.ofPattern("HH:mm:ss");

            for (AttendanceRecord record : session.getAllRecords()) {
                String[] line = {
                        record.getStudentId(),
                        record.getTimeIn() != null ? record.getTimeIn().format(timeFormatter) : "",
                        String.format("%.2f", record.getMatchScore()),
                        record.getIpAddress() != null ? record.getIpAddress() : "",
                        record.getStatus()
                };
                writer.writeNext(line);
            }
        }
        
        return fileName;
    }
}
