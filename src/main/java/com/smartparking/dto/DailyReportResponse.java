package com.smartparking.dto;

import com.smartparking.entity.ParkingHistory;

import java.time.LocalDate;
import java.util.List;

/** Response DTO for daily revenue summary and Notepad .txt report generation. */
public class DailyReportResponse {

    private LocalDate reportDate;
    private int totalEntries;
    private int totalRevenue;
    private String reportFilePath;
    private String reportText;
    private List<ParkingHistory> records;

    public LocalDate getReportDate() {
        return reportDate;
    }

    public void setReportDate(LocalDate reportDate) {
        this.reportDate = reportDate;
    }

    public int getTotalEntries() {
        return totalEntries;
    }

    public void setTotalEntries(int totalEntries) {
        this.totalEntries = totalEntries;
    }

    public int getTotalRevenue() {
        return totalRevenue;
    }

    public void setTotalRevenue(int totalRevenue) {
        this.totalRevenue = totalRevenue;
    }

    public String getReportFilePath() {
        return reportFilePath;
    }

    public void setReportFilePath(String reportFilePath) {
        this.reportFilePath = reportFilePath;
    }

    public String getReportText() {
        return reportText;
    }

    public void setReportText(String reportText) {
        this.reportText = reportText;
    }

    public List<ParkingHistory> getRecords() {
        return records;
    }

    public void setRecords(List<ParkingHistory> records) {
        this.records = records;
    }
}
