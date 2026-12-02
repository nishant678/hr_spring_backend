package com.hr.demo.hr.repository;

import com.hr.demo.hr.entity.PayrollEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface PayrollRepository extends JpaRepository<PayrollEntity, Long> {

    Optional<PayrollEntity> findByIdAndCompany_Id(Long id, Long companyId);

    List<PayrollEntity> findByCompany_IdAndYearAndMonthOrderByUser_IdAsc(Long companyId, int year, int month);

    Optional<PayrollEntity> findByUser_IdAndYearAndMonth(Long userId, int year, int month);

    long countByCompany_IdAndYearAndMonth(Long companyId, int year, int month);

    List<PayrollEntity> findByCompany_IdAndYearAndMonthAndStatus(Long companyId, int year, int month, String status);
}
