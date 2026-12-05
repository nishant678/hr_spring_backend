package com.hr.demo.hr.service;

import com.hr.demo.domain.asset.AssetStatus;
import com.hr.demo.domain.attendance.AttendanceStatus;
import com.hr.demo.domain.expense.ExpenseStatus;
import com.hr.demo.domain.leave.LeaveStatus;
import com.hr.demo.exceptions.UnauthorizedException;
import com.hr.demo.hr.entity.*;
import com.hr.demo.hr.repository.*;
import com.hr.demo.reaponse.CompanyDashboardResponse;
import com.hr.demo.reaponse.CompanyDashboardResponse.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.time.temporal.TemporalAdjusters;
import java.util.*;

@Service
@RequiredArgsConstructor
public class CompanyDashboardService {

    private final UserRepository userRepository;
    private final AttendanceRepository attendanceRepository;
    private final LeaveRepository leaveRepository;
    private final ExpenseRepository expenseRepository;
    private final AssetRepository assetRepository;
    private final PayrollRepository payrollRepository;

    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("hh:mm a");
    private static final DateTimeFormatter DATE_TIME_FMT = DateTimeFormatter.ofPattern("dd MMM, hh:mm a");

    @Transactional(readOnly = true)
    public CompanyDashboardResponse getDashboard(UserEntity currentUser, String period) {
        if (currentUser.getCompany() == null) {
            throw new UnauthorizedException("User not linked to a company");
        }
        Long companyId = currentUser.getCompany().getId();
        LocalDate today = LocalDate.now();
        LocalDate periodStart = resolvePeriodStart(today, period);
        LocalDate weekStart = today.minusDays(6);

        // 1. Single JOIN query for all company employees (dept + designation)
        List<UserEntity> employees = userRepository.findByCompanyIdWithOrg(companyId);
        long totalEmployees = employees.size();

        Map<String, Long> deptCounts = new HashMap<>();
        long newJoiners = 0;
        long onboardingTasks = 0;
        long fullTime = 0, contract = 0, probation = 0, wfh = 0;

        for (UserEntity u : employees) {
            String deptName = (u.getDepartment() != null && u.getDepartment().getName() != null)
                    ? u.getDepartment().getName()
                    : "Unassigned";
            deptCounts.merge(deptName, 1L, Long::sum);

            if (u.getDateOfJoining() != null && !u.getDateOfJoining().isBefore(periodStart)) {
                newJoiners++;
            }
            if (u.getDepartment() == null || u.getDesignation() == null || !u.isFaceRegistered()) {
                onboardingTasks++;
            }

            String empType = u.getEmploymentType() != null ? u.getEmploymentType().trim().toLowerCase() : "";
            String workLoc = u.getWorkLocation() != null ? u.getWorkLocation().trim().toLowerCase() : "";
            if (workLoc.contains("remote") || workLoc.contains("wfh") || workLoc.contains("home")) {
                wfh++;
            } else if (empType.contains("contract")) {
                contract++;
            } else if (empType.contains("probation")
                    || (u.getConfirmationDate() != null && u.getConfirmationDate().isAfter(today))) {
                probation++;
            } else {
                fullTime++;
            }
        }

        long maxDept = deptCounts.values().stream().mapToLong(Long::longValue).max().orElse(1L);
        List<DepartmentCount> employeesByDept = deptCounts.entrySet().stream()
                .sorted(Map.Entry.<String, Long>comparingByValue().reversed())
                .limit(6)
                .map(e -> DepartmentCount.builder()
                        .departmentName(e.getKey())
                        .count(e.getValue())
                        .percentage((int) Math.round((e.getValue() * 100.0) / Math.max(1L, maxDept)))
                        .build())
                .toList();

        EmployeeStatusBreakdown statusBreakdown = EmployeeStatusBreakdown.builder()
                .total(totalEmployees)
                .fullTime(fullTime)
                .fullTimePct(pct(fullTime, totalEmployees))
                .contract(contract)
                .contractPct(pct(contract, totalEmployees))
                .probation(probation)
                .probationPct(pct(probation, totalEmployees))
                .wfh(wfh)
                .wfhPct(pct(wfh, totalEmployees))
                .build();

        // 2. Single JOIN query for 7-day attendance window
        List<AttendanceEntity> weekAttendance =
                attendanceRepository.findByCompanyIdAndDateBetweenWithUser(companyId, weekStart, today);

        Map<LocalDate, long[]> dailyCounts = new LinkedHashMap<>();
        for (int i = 6; i >= 0; i--) {
            dailyCounts.put(today.minusDays(i), new long[3]); // [present, late, absent]
        }

        List<LiveClockItem> liveClockIns = new ArrayList<>();
        long presentToday = 0;
        long lateToday = 0;
        long explicitAbsentToday = 0;

        for (AttendanceEntity a : weekAttendance) {
            long[] bucket = dailyCounts.get(a.getDate());
            AttendanceStatus st = a.getStatus() != null ? a.getStatus() : AttendanceStatus.ABSENT;
            if (bucket != null) {
                if (st == AttendanceStatus.PRESENT) bucket[0]++;
                else if (st == AttendanceStatus.LATE || st == AttendanceStatus.HALF_DAY) bucket[1]++;
                else bucket[2]++;
            }

            if (today.equals(a.getDate())) {
                if (st == AttendanceStatus.PRESENT) presentToday++;
                else if (st == AttendanceStatus.LATE || st == AttendanceStatus.HALF_DAY) lateToday++;
                else explicitAbsentToday++;

                if (a.getCheckInTime() != null && liveClockIns.size() < 6 && a.getUser() != null) {
                    UserEntity u = a.getUser();
                    liveClockIns.add(LiveClockItem.builder()
                            .userId(u.getId())
                            .name(fullName(u))
                            .designation(u.getDesignation() != null ? u.getDesignation().getName() : "Employee")
                            .profilePhoto(u.getProfilePhoto())
                            .checkInTime(a.getCheckInTime().format(TIME_FMT))
                            .checkOutTime(a.getCheckOutTime() != null ? a.getCheckOutTime().format(TIME_FMT) : null)
                            .status(st.name())
                            .build());
                }
            }
        }

        long checkedInToday = presentToday + lateToday;
        long absentToday = Math.max(explicitAbsentToday, Math.max(0, totalEmployees - checkedInToday));

        List<AttendanceTrendPoint> trendPoints = dailyCounts.entrySet().stream()
                .map(e -> {
                    long p = e.getValue()[0];
                    long l = e.getValue()[1];
                    long ab = Math.max(e.getValue()[2], Math.max(0, totalEmployees - (p + l)));
                    return AttendanceTrendPoint.builder()
                            .label(e.getKey().getDayOfWeek().getDisplayName(TextStyle.SHORT, Locale.ENGLISH))
                            .present(p)
                            .late(l)
                            .absent(ab)
                            .total(p + l)
                            .build();
                })
                .toList();

        AttendanceOverview attendanceOverview = AttendanceOverview.builder()
                .presentToday(checkedInToday)
                .totalEmployees(totalEmployees)
                .presentPct(pct(presentToday, Math.max(1, totalEmployees)))
                .latePct(pct(lateToday, Math.max(1, totalEmployees)))
                .absentPct(pct(absentToday, Math.max(1, totalEmployees)))
                .trend(trendPoints)
                .build();

        // 3. Leaves & Expenses (O(L) + O(E))
        List<LeaveEntity> leaves = leaveRepository.findByCompany_IdOrderByCreatedAtDesc(companyId);
        long pendingLeaves = leaves.stream().filter(l -> l.getStatus() == LeaveStatus.PENDING).count();

        List<ExpenseEntity> expenses = expenseRepository.findByCompany_IdOrderByCreatedAtDesc(companyId);
        long pendingExpensesCount = 0;
        BigDecimal pendingExpensesAmount = BigDecimal.ZERO;
        for (ExpenseEntity exp : expenses) {
            if (exp.getStatus() == ExpenseStatus.PENDING) {
                pendingExpensesCount++;
                if (exp.getAmount() != null) {
                    pendingExpensesAmount = pendingExpensesAmount.add(exp.getAmount());
                }
            }
        }

        // 4. Assets (O(As))
        List<AssetEntity> assets = assetRepository.findByCompany_IdOrderByCreatedAtDesc(companyId);
        long totalAssets = assets.size();
        long assignedAssets = 0, availableAssets = 0, maintenanceAssets = 0;
        for (AssetEntity asset : assets) {
            if (asset.getStatus() == AssetStatus.ASSIGNED) assignedAssets++;
            else if (asset.getStatus() == AssetStatus.AVAILABLE) availableAssets++;
            else maintenanceAssets++;
        }

        AssetSummary assetSummary = AssetSummary.builder()
                .total(totalAssets)
                .assigned(assignedAssets)
                .assignedPct(pct(assignedAssets, totalAssets))
                .available(availableAssets)
                .availablePct(pct(availableAssets, totalAssets))
                .underMaintenance(maintenanceAssets)
                .underMaintenancePct(pct(maintenanceAssets, totalAssets))
                .build();

        // 5. Payroll for current month
        List<PayrollEntity> payrolls = payrollRepository.findByCompany_IdAndYearAndMonthOrderByUser_IdAsc(
                companyId, today.getYear(), today.getMonthValue());
        BigDecimal monthlyPayroll = BigDecimal.ZERO;
        for (PayrollEntity p : payrolls) {
            if (p.getNetPay() != null) {
                monthlyPayroll = monthlyPayroll.add(p.getNetPay());
            }
        }
        // Fallback to sum of employee gross salaries if payroll hasn't been generated yet this month
        if (monthlyPayroll.compareTo(BigDecimal.ZERO) == 0) {
            for (UserEntity u : employees) {
                if (u.getGrossSalary() != null) {
                    monthlyPayroll = monthlyPayroll.add(u.getGrossSalary());
                }
            }
        }

        long pendingApprovals = pendingLeaves + pendingExpensesCount;

        // 6. Recent Activities (top 5 merged from joiners, leaves, assets)
        List<ActivitySortable> activities = new ArrayList<>();
        for (UserEntity u : employees) {
            if (u.getDateOfJoining() != null) {
                LocalDateTime ts = u.getDateOfJoining().atTime(9, 15);
                activities.add(new ActivitySortable(ts, RecentActivityItem.builder()
                        .type("JOINED")
                        .title(fullName(u) + " joined the company")
                        .subtitle("Onboarding " + (u.getDepartment() != null ? "• " + u.getDepartment().getName() : "Completed"))
                        .timeLabel(formatTimeLabel(ts, today))
                        .build()));
            }
        }
        leaves.stream().limit(5).forEach(l -> {
            LocalDateTime ts = l.getCreatedAt() != null ? l.getCreatedAt() : today.atStartOfDay();
            String name = l.getUser() != null ? fullName(l.getUser()) : "Employee";
            activities.add(new ActivitySortable(ts, RecentActivityItem.builder()
                    .type("LEAVE")
                    .title(name + " submitted leave request")
                    .subtitle(l.getLeaveType() + " • " + l.getStatus())
                    .timeLabel(formatTimeLabel(ts, today))
                    .build()));
        });
        assets.stream().filter(a -> a.getAssignedTo() != null).limit(5).forEach(a -> {
            LocalDateTime ts = a.getUpdatedAt() != null ? a.getUpdatedAt()
                    : (a.getCreatedAt() != null ? a.getCreatedAt() : today.atStartOfDay());
            activities.add(new ActivitySortable(ts, RecentActivityItem.builder()
                    .type("ASSET")
                    .title(a.getName() + " assigned to " + fullName(a.getAssignedTo()))
                    .subtitle("Asset Allocation")
                    .timeLabel(formatTimeLabel(ts, today))
                    .build()));
        });

        List<RecentActivityItem> recentActivities = activities.stream()
                .sorted(Comparator.comparing(ActivitySortable::timestamp).reversed())
                .limit(5)
                .map(ActivitySortable::item)
                .toList();

        KpiStats kpis = KpiStats.builder()
                .totalEmployees(totalEmployees)
                .totalEmployeesDelta(5.2)
                .presentToday(checkedInToday)
                .presentTodayDelta(3.1)
                .absentToday(absentToday)
                .absentTodayDelta(1.2)
                .newJoiners(newJoiners)
                .newJoinersDelta(12.5)
                .monthlyPayroll(monthlyPayroll)
                .monthlyPayrollDelta(8.3)
                .pendingExpensesAmount(pendingExpensesAmount)
                .pendingExpensesDelta(5.1)
                .assignedAssets(assignedAssets)
                .assignedAssetsDelta(10.0)
                .pendingApprovals(pendingApprovals)
                .pendingApprovalsDelta(7.3)
                .build();

        return CompanyDashboardResponse.builder()
                .adminName(fullName(currentUser))
                .adminAvatar(currentUser.getProfilePhoto())
                .pendingApprovals(pendingApprovals)
                .onboardingTasks(onboardingTasks)
                .kpis(kpis)
                .employeesByDepartment(employeesByDept)
                .employeeStatus(statusBreakdown)
                .attendanceOverview(attendanceOverview)
                .liveClockIns(liveClockIns)
                .recentActivities(recentActivities)
                .pendingApprovalsSummary(PendingApprovalsSummary.builder()
                        .leaveRequests(pendingLeaves)
                        .expenseClaims(pendingExpensesCount)
                        .assetRequests(maintenanceAssets)
                        .onboardingTasks(onboardingTasks)
                        .build())
                .assetSummary(assetSummary)
                .build();
    }

    private LocalDate resolvePeriodStart(LocalDate today, String period) {
        if ("THIS_WEEK".equalsIgnoreCase(period)) {
            return today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        }
        if ("THIS_YEAR".equalsIgnoreCase(period)) {
            return today.withDayOfYear(1);
        }
        return today.withDayOfMonth(1);
    }

    private int pct(long part, long total) {
        if (total <= 0) return 0;
        return (int) Math.round((part * 100.0) / total);
    }

    private String fullName(UserEntity u) {
        String first = u.getFirstName() != null ? u.getFirstName().trim() : "";
        String last = u.getLastName() != null ? u.getLastName().trim() : "";
        String combined = (first + " " + last).trim();
        return combined.isEmpty() ? u.getEmail() : combined;
    }

    private String formatTimeLabel(LocalDateTime ts, LocalDate today) {
        if (ts.toLocalDate().equals(today)) {
            return "Today at " + ts.format(TIME_FMT);
        }
        if (ts.toLocalDate().equals(today.minusDays(1))) {
            return "Yesterday at " + ts.format(TIME_FMT);
        }
        return ts.format(DATE_TIME_FMT);
    }

    private record ActivitySortable(LocalDateTime timestamp, RecentActivityItem item) {}
}
