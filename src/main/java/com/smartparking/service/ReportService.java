package com.smartparking.service;

import com.smartparking.dto.DailyReportResponse;
import com.smartparking.entity.ParkingHistory;
import com.smartparking.repository.ParkingHistoryRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * Generates accurate End-of-Day revenue reports from MySQL 'parking_history'
 * and writes Notepad-friendly .txt files (reports/todays_report.txt & dated archive).
 *
 * Fixes the old console app bug where ReportManager dumped all dates together.
 */
@Service
public class ReportService {

    private static final DateTimeFormatter DT_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final ParkingHistoryRepository historyRepository;
    private final Path reportsDirectory;

    public ReportService(ParkingHistoryRepository historyRepository,
                         @Value("${app.reports.directory:reports}") String reportsDir) {
        this.historyRepository = historyRepository;
        this.reportsDirectory = Paths.get(reportsDir);
    }

    /**
     * Queries only the requested date (defaults to today), formats the Notepad .txt report,
     * writes it to reports/todays_report.txt (and reports/report_YYYY-MM-DD.txt), and returns details.
     */
    public DailyReportResponse generateDailyReport(LocalDate date) {
        LocalDate targetDate = (date != null) ? date : LocalDate.now();
        List<ParkingHistory> records = historyRepository.findByRecordDateOrderByExitTimeAsc(targetDate);

        int totalRevenue = records.stream()
                .mapToInt(r -> r.getTotalFee() != null ? r.getTotalFee() : 0)
                .sum();

        String reportText = buildNotepadReportText(targetDate, records, totalRevenue);
        Path savedPath = writeReportFiles(targetDate, reportText);

        DailyReportResponse response = new DailyReportResponse();
        response.setReportDate(targetDate);
        response.setTotalEntries(records.size());
        response.setTotalRevenue(totalRevenue);
        response.setReportFilePath(savedPath.toString());
        response.setReportText(reportText);
        response.setRecords(records);
        return response;
    }

    private String buildNotepadReportText(LocalDate date, List<ParkingHistory> records, int totalRevenue) {
        StringBuilder sb = new StringBuilder();
        sb.append("=========== TODAY'S PARKING REPORT ===========\r\n\r\n");
        sb.append("Date: ").append(date).append("\r\n\r\n");

        if (records.isEmpty()) {
            sb.append("No completed, cancelled, or expired entries recorded for this date.\r\n");
        } else {
            int serial = 1;
            for (ParkingHistory h : records) {
                sb.append(serial++).append(" | ")
                        .append(nullSafe(h.getTicketId())).append(" | ")
                        .append(nullSafe(h.getSlotNumber())).append(" | ")
                        .append(nullSafe(h.getBookingType())).append(" | ")
                        .append(nullSafe(h.getOwnerName())).append(" | ")
                        .append(nullSafe(h.getVehicleType())).append(" | ")
                        .append(nullSafe(h.getVehicleNumber())).append(" | ")
                        .append(h.getEntryTime() != null ? h.getEntryTime().format(DT_FMT) : "-").append(" | ")
                        .append(h.getExitTime() != null ? h.getExitTime().format(DT_FMT) : "-").append(" | ")
                        .append(nullSafe(h.getParkingDuration())).append(" | ")
                        .append(nullSafe(h.getStatus())).append(" | Rs.")
                        .append(h.getTotalFee() != null ? h.getTotalFee() : 0);

                if (h.getRefundAmount() != null && h.getRefundAmount() > 0) {
                    sb.append(" (Refunded Rs.").append(h.getRefundAmount()).append(")");
                }
                sb.append("\r\n");
            }
        }

        sb.append("\r\n----------------------------------------------\r\n");
        sb.append("Total Records Settled: ").append(records.size()).append("\r\n");
        sb.append("Total Revenue: Rs.").append(totalRevenue).append("\r\n");
        return sb.toString();
    }

    private Path writeReportFiles(LocalDate date, String content) {
        try {
            Files.createDirectories(reportsDirectory);
            Path todaysPath = reportsDirectory.resolve("todays_report.txt");
            Path datedPath = reportsDirectory.resolve("report_" + date + ".txt");

            Files.writeString(todaysPath, content, StandardCharsets.UTF_8);
            Files.writeString(datedPath, content, StandardCharsets.UTF_8);
            return todaysPath;
        } catch (IOException e) {
            throw new RuntimeException("Failed to write daily report file: " + e.getMessage(), e);
        }
    }

    private String nullSafe(String val) {
        return val != null ? val : "-";
    }
}
