package com.hr.demo.reaponse;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CompanyDashboardResponse {

    private String adminName;
    private String adminAvatar;
    private long pendingApprovals;
    private long onboardingTasks;

    private KpiStats kpis;
    private List<DepartmentCount> employeesByDepartment;
    private EmployeeStatusBreakdown employeeStatus;
    private AttendanceOverview attendanceOverview;
    private List<LiveClockItem> liveClockIns;
    private List<RecentActivityItem> recentActivities;
    private PendingApprovalsSummary pendingApprovalsSummary;
    private AssetSummary assetSummary;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class KpiStats {
        private long totalEmployees;
        private double totalEmployeesDelta;
        private long presentToday;
        private double presentTodayDelta;
        private long absentToday;
        private double absentTodayDelta;
        private long newJoiners;
        private double newJoinersDelta;
        private BigDecimal monthlyPayroll;
        private double monthlyPayrollDelta;
        private BigDecimal pendingExpensesAmount;
        private double pendingExpensesDelta;
        private long assignedAssets;
        private double assignedAssetsDelta;
        private long pendingApprovals;
        private double pendingApprovalsDelta;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class DepartmentCount {
        private String departmentName;
        private long count;
        private int percentage;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class EmployeeStatusBreakdown {
        private long total;
        private long fullTime;
        private int fullTimePct;
        private long contract;
        private int contractPct;
        private long probation;
        private int probationPct;
        private long wfh;
        private int wfhPct;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class AttendanceOverview {
        private long presentToday;
        private long totalEmployees;
        private int presentPct;
        private int latePct;
        private int absentPct;
        private List<AttendanceTrendPoint> trend;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class AttendanceTrendPoint {
        private String label;
        private long present;
        private long late;
        private long absent;
        private long total;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class LiveClockItem {
        private Long userId;
        private String name;
        private String designation;
        private String profilePhoto;
        private String checkInTime;
        private String checkOutTime;
        private String status;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class RecentActivityItem {
        private String type; // JOINED | LEAVE | ASSET | EXPENSE
        private String title;
        private String subtitle;
        private String timeLabel;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PendingApprovalsSummary {
        private long leaveRequests;
        private long expenseClaims;
        private long assetRequests;
        private long onboardingTasks;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class AssetSummary {
        private long total;
        private long assigned;
        private int assignedPct;
        private long available;
        private int availablePct;
        private long underMaintenance;
        private int underMaintenancePct;
    }
}
