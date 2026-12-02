package com.hr.demo.hr.repository;

import com.hr.demo.hr.entity.AnnouncementEntity;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface AnnouncementRepository extends JpaRepository<AnnouncementEntity, Long> {

    Optional<AnnouncementEntity> findByIdAndCompany_Id(Long id, Long companyId);

    List<AnnouncementEntity> findByCompany_IdOrderByPinnedDescCreatedAtDesc(
        Long companyId,
        Pageable pageable
    );

    @Query("""
        SELECT a FROM AnnouncementEntity a
        WHERE a.company.id = :companyId
          AND a.active = true
        ORDER BY a.pinned DESC, a.createdAt DESC
    """)
    List<AnnouncementEntity> findActiveForCompany(
        @Param("companyId") Long companyId,
        Pageable pageable
    );
}