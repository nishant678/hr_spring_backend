package com.hr.demo.hr.repository;

import com.hr.demo.domain.user.Role;
import com.hr.demo.hr.entity.UserEntity;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface UserRepository extends JpaRepository<UserEntity, Long> {

    @EntityGraph(attributePaths = { "company" })
    Optional<UserEntity> findByEmail(String email);

    boolean existsByRole(Role role);

    boolean existsByEmail(String email);

    long countByCompany_Id(Long companyId);

    long countByCompany_IdAndShift(Long companyId, String shift);

    List<UserEntity> findByCompany_Id(Long companyId);

    @EntityGraph(attributePaths = { "department", "designation" })
    @org.springframework.data.jpa.repository.Query("SELECT u FROM UserEntity u WHERE u.company.id = :companyId")
    List<UserEntity> findByCompanyIdWithOrg(@org.springframework.data.repository.query.Param("companyId") Long companyId);

    Optional<UserEntity> findByEmployeeId(String employeeId);
}
