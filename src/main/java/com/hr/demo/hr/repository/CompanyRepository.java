package com.hr.demo.hr.repository;
import com.hr.demo.domain.company.CompanyStatus;
import com.hr.demo.domain.user.SubscriptionPlan;
import com.hr.demo.hr.entity.CompanyEntity;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/**
 * Spring Data JPA repository for CompanyEntity.
 */
@Repository
public interface CompanyRepository extends JpaRepository<CompanyEntity, Long>, JpaSpecificationExecutor<CompanyEntity> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select company from CompanyEntity company where company.id = :id")
    Optional<CompanyEntity> findByIdForPayrollUpdate(@Param("id") Long id);

    // ================= CREATE VALIDATION =================

    // case insensitive duplicate prevention (IMPORTANT)
    boolean existsByEmailIgnoreCase(String email);

    boolean existsByPhone(String phone);

    List<CompanyEntity> findAllByOrderByIdDesc();

    long countBySubscriptionPlanAndStatus(SubscriptionPlan plan, CompanyStatus status);


    // ================= LOGIN / TENANT DETECTION =================

    // detect company during login using email domain
    Optional<CompanyEntity> findByEmailIgnoreCase(String email);

    // allow login only if ACTIVE
    Optional<CompanyEntity> findByIdAndStatus(Long id, CompanyStatus status);


    // ================= ADMIN PANEL =================

    // listing with filter
    List<CompanyEntity> findAllByStatus(CompanyStatus status);

    Page<CompanyEntity> findAllByStatus(CompanyStatus status, Pageable pageable);


    // ================= SUBSCRIPTION MANAGEMENT =================

    // expired companies
    List<CompanyEntity> findBySubscriptionEndBeforeAndStatus(
            LocalDate date,
            CompanyStatus status
    );

    // expiring soon (cron reminder)
    List<CompanyEntity> findBySubscriptionEndBetweenAndStatus(
            LocalDate start,
            LocalDate end,
            CompanyStatus status
    );


    // ================= BILLING / ANALYTICS =================

    long countByStatus(CompanyStatus status);

    long countBySubscriptionPlan(SubscriptionPlan plan);
}
