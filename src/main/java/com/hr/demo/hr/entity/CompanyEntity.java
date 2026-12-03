package com.hr.demo.hr.entity;

import com.hr.demo.domain.company.CompanyStatus;
import com.hr.demo.domain.company.IndustryType;
import com.hr.demo.domain.user.SubscriptionPlan;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.DynamicUpdate;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Entity
@DynamicUpdate
@Table(name = "companies")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CompanyEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // ===== BASIC INFO =====
    @Column(nullable = false)
    private String companyName;

    @Column(nullable = false)
    private String ownerName;

    @Column(unique = true, nullable = false)
    private String email;

    @Column(unique = true, nullable = false)
    private String phone;

    private String website;

    @Column(name = "logo_url", columnDefinition = "TEXT")
    private String logoUrl;

    // ===== INDUSTRY =====
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private IndustryType industryType;

    // ===== ADDRESS =====
    private String address;
    private String city;
    private String state;
    private String country;
    private String postalCode;

    // ===== LEGAL & TAX =====
    private String gstNumber;
    private String panNumber;

    // ===== SUBSCRIPTION =====
    @Enumerated(EnumType.STRING)
    private SubscriptionPlan subscriptionPlan;

    private Integer employeeLimit;

    private LocalDate subscriptionStart;
    private LocalDate subscriptionEnd;

    // ===== COMPANY SETTINGS =====
    private String timezone; // e.g., "Asia/Kolkata"
    private String currency; // e.g., "INR"
    private Boolean attendanceMandatory; // Employees must mark attendance
    @Builder.Default
    @Column(nullable = false, columnDefinition = "boolean default false")
    private boolean faceVerificationAttendance = false;
    @Builder.Default
    @Column(nullable = false, columnDefinition = "boolean default false")
    private boolean taskEnabled = false;
    private Double officeLatitude;
    private Double officeLongitude;
    private Integer officeRadiusMeters;
    private Boolean autoEmailReports; // Auto-send attendance reports

    @Enumerated(EnumType.STRING)
    private CompanyStatus status;

    // ===== MULTI-TENANT RELATION =====
    @OneToMany(mappedBy = "company", fetch = FetchType.LAZY, cascade = CascadeType.ALL)
    private List<UserEntity> users;

    // ===== AUDIT =====
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    @PrePersist
    public void prePersist() {
        createdAt = LocalDateTime.now();

        if (status == null)
            status = CompanyStatus.ACTIVE;

        if (subscriptionStart == null)
            subscriptionStart = LocalDate.now();

        if (timezone == null)
            timezone = "Asia/Kolkata"; // default timezone

        if (currency == null)
            currency = "INR"; // default currency
        if (industryType == null)
            industryType = IndustryType.OTHER;

    }

    @PreUpdate
    public void preUpdate() {
        updatedAt = LocalDateTime.now();
    }
}
