package com.hr.demo.hr.service.impl;

import com.hr.demo.domain.attendance.AttendanceStatus;
import com.hr.demo.hr.entity.AttendanceEntity;
import com.hr.demo.hr.entity.CompanyEntity;
import com.hr.demo.hr.entity.UserEntity;
import com.hr.demo.exceptions.BadRequestException;
import com.hr.demo.exceptions.ResourceNotFoundException;
import com.hr.demo.reaponse.AttendanceResponse;
import com.hr.demo.hr.repository.AttendanceRepository;
import com.hr.demo.hr.repository.CompanyRepository;
import com.hr.demo.hr.repository.UserRepository;
import com.hr.demo.hr.service.AttendanceService;
import com.hr.demo.hr.service.FileStorageService;
import com.hr.demo.hr.service.faceverify.FaceRecognitionService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional
public class AttendanceServiceImpl implements AttendanceService {

    private final AttendanceRepository attendanceRepository;
    private final UserRepository userRepository;
    private final CompanyRepository companyRepository;
    private final FileStorageService fileStorageService;
    private final FaceRecognitionService faceRecognitionService;

    @Override
    public AttendanceResponse checkIn(Long userId, Long companyId, Double latitude, Double longitude,
                                      String locationAddress, MultipartFile faceImage,
                                      String checkInTime, String date) {
        validateNotAlreadyCheckedIn(userId, date);

        UserEntity user = findUser(userId);
        CompanyEntity company = findCompany(companyId);

        validateOfficeLocation(company, latitude, longitude);

        LocalDate today = LocalDate.parse(date);
        LocalTime now = LocalTime.parse(checkInTime, DateTimeFormatter.ofPattern("HH:mm:ss"));

        verifyAttendanceFace(user, company, faceImage);
        String faceImageUrl = company.isFaceVerificationAttendance()
                ? fileStorageService.storeFile(faceImage, companyId, userId) : null;

        AttendanceStatus status = determineStatus(now);
        double hours = 0.0;

        AttendanceEntity attendance = AttendanceEntity.builder()
                .date(today)
                .checkInTime(now)
                .status(status)
                .faceImageUrl(faceImageUrl)
                .hoursWorked(hours)
                .latitude(latitude)
                .longitude(longitude)
                .locationAddress(locationAddress)
                .user(user)
                .company(company)
                .build();

        attendanceRepository.save(attendance);
        return new AttendanceResponse(attendance);
    }

    private void validateOfficeLocation(CompanyEntity company, Double latitude, Double longitude) {
        Integer radius = company.getOfficeRadiusMeters();
        if (radius == null) {
            return;
        }
        if (latitude == null || longitude == null
                || !Double.isFinite(latitude) || !Double.isFinite(longitude)
                || Math.abs(latitude) > 90 || Math.abs(longitude) > 180) {
            throw new BadRequestException("Enable GPS and allow location access to check in.");
        }

        double officeLatitude = Math.toRadians(company.getOfficeLatitude());
        double employeeLatitude = Math.toRadians(latitude);
        double halfLatitudeDelta = Math.sin((employeeLatitude - officeLatitude) / 2);
        double halfLongitudeDelta = Math.sin(Math.toRadians(longitude - company.getOfficeLongitude()) / 2);
        double haversine = halfLatitudeDelta * halfLatitudeDelta
                + Math.cos(officeLatitude) * Math.cos(employeeLatitude)
                * halfLongitudeDelta * halfLongitudeDelta;
        double distanceMeters = 2 * 6_371_000 * Math.asin(Math.sqrt(Math.min(1, haversine)));
        if (distanceMeters > radius) {
            throw new BadRequestException("You are outside the office check-in radius (" + radius + " m).");
        }
    }

    @Override
    public AttendanceResponse checkOut(Long userId, Long companyId, String checkOutTime, String date,
                                       MultipartFile faceImage) {
        LocalDate today = LocalDate.parse(date);
        AttendanceEntity attendance = attendanceRepository.findByUser_IdAndDate(userId, today)
                .orElseThrow(() -> new BadRequestException("No check-in found for today"));

        if (attendance.getCheckOutTime() != null) {
            throw new BadRequestException("Already checked out today");
        }

        verifyAttendanceFace(findUser(userId), findCompany(companyId), faceImage);

        LocalTime now = LocalTime.parse(checkOutTime, DateTimeFormatter.ofPattern("HH:mm:ss"));
        attendance.setCheckOutTime(now);

        double hours = ChronoUnit.MINUTES.between(attendance.getCheckInTime(), now) / 60.0;
        attendance.setHoursWorked(Math.round(hours * 100.0) / 100.0);

        attendanceRepository.save(attendance);
        return new AttendanceResponse(attendance);
    }

    @Override
    @Transactional(readOnly = true)
    public List<AttendanceResponse> getMyAttendance(Long userId) {
        findUser(userId);
        return attendanceRepository.findByUser_IdOrderByDateDescCheckInTimeDesc(userId)
                .stream()
                .map(AttendanceResponse::new)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<AttendanceResponse> getTodayAttendance(Long companyId) {
        return attendanceRepository.findByCompany_IdAndDate(companyId, LocalDate.now())
                .stream()
                .map(AttendanceResponse::new)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<AttendanceResponse> getCompanyAttendance(Long companyId) {
        return attendanceRepository.findByCompany_IdOrderByDateDescCheckInTimeDesc(companyId)
                .stream()
                .map(AttendanceResponse::new)
                .toList();
    }

    private void validateNotAlreadyCheckedIn(Long userId, String date) {
        LocalDate today = LocalDate.parse(date);
        attendanceRepository.findByUser_IdAndDate(userId, today)
                .ifPresent(a -> {
                    if (a.getCheckOutTime() == null) {
                        throw new BadRequestException("Already checked in today. Please check out first.");
                    }
                });
    }

    private void verifyAttendanceFace(UserEntity user, CompanyEntity company, MultipartFile image) {
        if (user.getCompany() == null || !company.getId().equals(user.getCompany().getId())) {
            throw new BadRequestException("Company does not match the employee");
        }
        if (company.getStatus() != com.hr.demo.domain.company.CompanyStatus.ACTIVE) {
            throw new BadRequestException("Company is inactive");
        }
        // Only the server-owned company policy can disable biometric attendance.
        if (!company.isFaceVerificationAttendance()) return;
        if (image == null || image.isEmpty()) {
            throw new BadRequestException("FACE_IMAGE_REQUIRED: Capture a fresh selfie for attendance");
        }
        String employeeId = user.getEmployeeId() != null && !user.getEmployeeId().isBlank()
                ? user.getEmployeeId() : String.valueOf(user.getId());
        var result = faceRecognitionService.verify(employeeId, image);
        if (!result.matched()) {
            throw new BadRequestException(result.reason() + ": " + result.message());
        }
    }

    private AttendanceStatus determineStatus(LocalTime checkInTime) {
        LocalTime lateThreshold = LocalTime.of(10, 0);
        if (checkInTime.isAfter(LocalTime.of(14, 0))) {
            return AttendanceStatus.HALF_DAY;
        }
        if (checkInTime.isAfter(lateThreshold)) {
            return AttendanceStatus.LATE;
        }
        return AttendanceStatus.PRESENT;
    }

    private UserEntity findUser(Long userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }

    private CompanyEntity findCompany(Long companyId) {
        return companyRepository.findById(companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Company not found"));
    }
}
