package com.hr.demo.hr.service;

import com.hr.demo.exceptions.BadRequestException;
import com.hr.demo.exceptions.ResourceNotFoundException;
import com.hr.demo.hr.entity.CompanyEntity;
import com.hr.demo.hr.entity.PayrollEntity;
import com.hr.demo.hr.entity.UserEntity;
import com.hr.demo.hr.repository.AttendanceRepository;
import com.hr.demo.hr.repository.CompanyRepository;
import com.hr.demo.hr.repository.HolidayRepository;
import com.hr.demo.hr.repository.LeaveRepository;
import com.hr.demo.hr.repository.PayrollRepository;
import com.hr.demo.hr.repository.UserRepository;
import com.hr.demo.hr.service.impl.PayrollServiceImpl;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

class PayrollServiceTest {

    private final PayrollRepository payroll = mock(PayrollRepository.class);
    private final UserRepository users = mock(UserRepository.class);
    private final CompanyRepository companies = mock(CompanyRepository.class);
    private final PayrollService service = new PayrollServiceImpl(payroll, users, companies,
            mock(AttendanceRepository.class), mock(LeaveRepository.class), mock(HolidayRepository.class));

    @Test
    void reprocessingDoesNotDeletePaidRecords() {
        var existing = List.of(PayrollEntity.builder().status("PAID").build());
        when(companies.findByIdForPayrollUpdate(1L)).thenReturn(Optional.of(new CompanyEntity()));
        when(users.findByCompany_Id(1L)).thenReturn(List.of(new UserEntity()));
        when(payroll.findByCompany_IdAndYearAndMonthOrderByUser_IdAsc(1L, 2026, 11)).thenReturn(existing);

        assertThrows(BadRequestException.class, () -> service.processPayroll(1L, 2026, 11));
        verify(payroll, never()).deleteAll(existing);
    }

    @Test
    void payrollLookupAndPaymentRequireCompanyMatch() {
        when(companies.findByIdForPayrollUpdate(1L)).thenReturn(Optional.of(new CompanyEntity()));
        when(payroll.findByIdAndCompany_Id(9L, 1L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> service.getPayrollRecord(1L, 9L));
        assertThrows(ResourceNotFoundException.class, () -> service.markAsPaid(1L, 9L));
        verify(payroll, never()).save(any());
    }

    @Test
    void repeatedPaymentKeepsOriginalPaidDate() {
        var paidDate = LocalDate.of(2026, 11, 30);
        var record = PayrollEntity.builder().user(new UserEntity()).status("PAID").paidDate(paidDate).build();
        when(companies.findByIdForPayrollUpdate(1L)).thenReturn(Optional.of(new CompanyEntity()));
        when(payroll.findByIdAndCompany_Id(9L, 1L)).thenReturn(Optional.of(record));

        assertEquals(paidDate.toString(), service.markAsPaid(1L, 9L).getPaidDate());
        verify(payroll, never()).save(any());
    }
}
