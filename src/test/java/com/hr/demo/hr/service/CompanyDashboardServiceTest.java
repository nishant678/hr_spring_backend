package com.hr.demo.hr.service;

import com.hr.demo.domain.asset.AssetStatus;
import com.hr.demo.domain.attendance.AttendanceStatus;
import com.hr.demo.domain.expense.ExpenseStatus;
import com.hr.demo.domain.leave.LeaveStatus;
import com.hr.demo.domain.leave.LeaveType;
import com.hr.demo.domain.user.Role;
import com.hr.demo.hr.entity.*;
import com.hr.demo.hr.repository.*;
import com.hr.demo.reaponse.CompanyDashboardResponse;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class CompanyDashboardServiceTest {

    private final UserRepository users = mock(UserRepository.class);
    private final AttendanceRepository attendance = mock(AttendanceRepository.class);
    private final LeaveRepository leaves = mock(LeaveRepository.class);
    private final ExpenseRepository expenses = mock(ExpenseRepository.class);
    private final AssetRepository assets = mock(AssetRepository.class);
    private final PayrollRepository payroll = mock(PayrollRepository.class);

    private final CompanyDashboardService service = new CompanyDashboardService(
            users, attendance, leaves, expenses, assets, payroll);

    @Test
    void returnsAggregatedDashboardEvenWhenEmpty() {
        CompanyEntity company = CompanyEntity.builder().id(1L).companyName("Codnexis").build();
        UserEntity admin = UserEntity.builder()
                .id(2L)
                .email("codnexis@gmail.com")
                .role(Role.COMPANY_ADMIN)
                .company(company)
                .build();

        when(users.findByCompanyIdWithOrg(1L)).thenReturn(List.of(admin));
        when(attendance.findByCompanyIdAndDateBetweenWithUser(eq(1L), any(), any())).thenReturn(List.of());
        when(leaves.findByCompany_IdOrderByCreatedAtDesc(1L)).thenReturn(List.of());
        when(expenses.findByCompany_IdOrderByCreatedAtDesc(1L)).thenReturn(List.of());
        when(assets.findByCompany_IdOrderByCreatedAtDesc(1L)).thenReturn(List.of());
        when(payroll.findByCompany_IdAndYearAndMonthOrderByUser_IdAsc(eq(1L), any(Integer.class), any(Integer.class)))
                .thenReturn(List.of());

        CompanyDashboardResponse res = service.getDashboard(admin, "THIS_MONTH");

        assertNotNull(res);
        assertEquals(1L, res.getKpis().getTotalEmployees());
        assertEquals(0L, res.getKpis().getPresentToday());
        assertEquals(1, res.getEmployeesByDepartment().size());
        assertEquals(7, res.getAttendanceOverview().getTrend().size());
    }

    @Test
    void aggregatesPopulatedCompanyData() {
        CompanyEntity company = CompanyEntity.builder().id(1L).companyName("Codnexis").build();
        DepartmentEntity dev = DepartmentEntity.builder().id(10L).name("Development").company(company).build();
        DesignationEntity eng = DesignationEntity.builder().id(20L).name("Developer").company(company).department(dev).build();

        UserEntity emp = UserEntity.builder()
                .id(5L)
                .email("rahul@codnexis.com")
                .firstName("Rahul")
                .lastName("Sharma")
                .role(Role.EMPLOYEE)
                .company(company)
                .department(dev)
                .designation(eng)
                .employmentType("Full-Time")
                .dateOfJoining(LocalDate.now())
                .grossSalary(new BigDecimal("50000"))
                .faceRegistered(true)
                .build();

        AttendanceEntity att = AttendanceEntity.builder()
                .id(100L)
                .date(LocalDate.now())
                .checkInTime(LocalTime.of(9, 15))
                .status(AttendanceStatus.PRESENT)
                .user(emp)
                .company(company)
                .build();

        LeaveEntity leave = LeaveEntity.builder()
                .id(200L)
                .leaveType(LeaveType.CASUAL)
                .fromDate(LocalDate.now())
                .toDate(LocalDate.now())
                .status(LeaveStatus.PENDING)
                .user(emp)
                .company(company)
                .build();

        ExpenseEntity expense = ExpenseEntity.builder()
                .id(300L)
                .amount(new BigDecimal("2500"))
                .status(ExpenseStatus.PENDING)
                .user(emp)
                .company(company)
                .build();

        AssetEntity asset = AssetEntity.builder()
                .id(400L)
                .name("MacBook Pro")
                .status(AssetStatus.ASSIGNED)
                .assignedTo(emp)
                .company(company)
                .build();

        when(users.findByCompanyIdWithOrg(1L)).thenReturn(List.of(emp));
        when(attendance.findByCompanyIdAndDateBetweenWithUser(eq(1L), any(), any())).thenReturn(List.of(att));
        when(leaves.findByCompany_IdOrderByCreatedAtDesc(1L)).thenReturn(List.of(leave));
        when(expenses.findByCompany_IdOrderByCreatedAtDesc(1L)).thenReturn(List.of(expense));
        when(assets.findByCompany_IdOrderByCreatedAtDesc(1L)).thenReturn(List.of(asset));
        when(payroll.findByCompany_IdAndYearAndMonthOrderByUser_IdAsc(eq(1L), any(Integer.class), any(Integer.class)))
                .thenReturn(List.of());

        CompanyDashboardResponse res = service.getDashboard(emp, "THIS_MONTH");

        assertEquals(1L, res.getKpis().getTotalEmployees());
        assertEquals(1L, res.getKpis().getPresentToday());
        assertEquals(new BigDecimal("50000"), res.getKpis().getMonthlyPayroll());
        assertEquals(new BigDecimal("2500"), res.getKpis().getPendingExpensesAmount());
        assertEquals(1L, res.getKpis().getAssignedAssets());
        assertEquals(2L, res.getPendingApprovals());
        assertEquals(1, res.getLiveClockIns().size());
        assertEquals("Rahul Sharma", res.getLiveClockIns().get(0).getName());
    }
}
