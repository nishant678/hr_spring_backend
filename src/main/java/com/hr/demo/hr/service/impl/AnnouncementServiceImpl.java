package com.hr.demo.hr.service.impl;

import com.hr.demo.domain.user.Role;
import com.hr.demo.exceptions.BadRequestException;
import com.hr.demo.exceptions.ResourceNotFoundException;
import com.hr.demo.exceptions.UnauthorizedException;
import com.hr.demo.hr.entity.AnnouncementEntity;
import com.hr.demo.hr.entity.CompanyEntity;
import com.hr.demo.hr.entity.UserEntity;
import com.hr.demo.hr.repository.AnnouncementRepository;
import com.hr.demo.hr.service.AnnouncementService;
import com.hr.demo.hr.service.FileStorageService;
import com.hr.demo.reaponse.AnnouncementResponse;
import com.hr.demo.util.SecurityUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional
public class AnnouncementServiceImpl implements AnnouncementService {

    private static final int DEFAULT_ADMIN_LIMIT = 200;
    private static final int MAX_ADMIN_LIMIT = 500;
    private static final int DEFAULT_ACTIVE_LIMIT = 50;
    private static final int MAX_ACTIVE_LIMIT = 100;

    private final AnnouncementRepository announcementRepository;
    private final FileStorageService fileStorageService;
    private final SecurityUtil securityUtil;

    private UserEntity requireCompanyUser() {
        UserEntity user = securityUtil.getCurrentUser()
                .orElseThrow(() -> new UnauthorizedException("Unauthenticated"));
        if (user.getCompany() == null) {
            throw new UnauthorizedException("User is not linked to a company");
        }
        return user;
    }

    private UserEntity requireAdminOrHr() {
        UserEntity user = requireCompanyUser();
        Role role = user.getRole();
        if (role != Role.COMPANY_ADMIN && role != Role.HR && role != Role.MASTER_ADMIN) {
            throw new UnauthorizedException("Only company admins or HR can manage announcements");
        }
        return user;
    }

    private String cleanText(String value) {
        return value == null ? "" : value.trim();
    }

    private String resolveDisplayName(UserEntity user) {
        String first = user.getFirstName() != null ? user.getFirstName().trim() : "";
        String last = user.getLastName() != null ? user.getLastName().trim() : "";
        String full = (first + " " + last).trim();
        return full.isEmpty() ? user.getEmail() : full;
    }

    private void validateContentOrImage(String content, String imageUrl) {
        boolean hasContent = content != null && !content.isBlank();
        boolean hasImage = imageUrl != null && !imageUrl.isBlank();
        if (!hasContent && !hasImage) {
            throw new BadRequestException("Either announcement message or image is required");
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<AnnouncementResponse> getCompanyAnnouncements(int limit) {
        UserEntity user = requireCompanyUser();
        CompanyEntity company = user.getCompany();
        Long companyId = company.getId();
        String companyName = company.getCompanyName();

        int bounded = limit <= 0 ? DEFAULT_ADMIN_LIMIT : Math.min(limit, MAX_ADMIN_LIMIT);
        return announcementRepository
                .findByCompany_IdOrderByPinnedDescCreatedAtDesc(companyId, PageRequest.of(0, bounded))
                .stream()
                .map(entity -> new AnnouncementResponse(entity, companyId, companyName))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<AnnouncementResponse> getActiveCompanyAnnouncements(int limit) {
        UserEntity user = requireCompanyUser();
        CompanyEntity company = user.getCompany();
        Long companyId = company.getId();
        String companyName = company.getCompanyName();

        int bounded = limit <= 0 ? DEFAULT_ACTIVE_LIMIT : Math.min(limit, MAX_ACTIVE_LIMIT);
        return announcementRepository
                .findActiveForCompany(companyId, PageRequest.of(0, bounded))
                .stream()
                .map(entity -> new AnnouncementResponse(entity, companyId, companyName))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public AnnouncementResponse getAnnouncement(Long id) {
        UserEntity user = requireCompanyUser();
        CompanyEntity company = user.getCompany();
        AnnouncementEntity entity = announcementRepository
                .findByIdAndCompany_Id(id, company.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Announcement not found"));
        return new AnnouncementResponse(entity, company.getId(), company.getCompanyName());
    }

    @Override
    public AnnouncementResponse createAnnouncement(
            String title,
            String content,
            Boolean pinned,
            Boolean active,
            MultipartFile image,
            String imageUrl) {
        UserEntity actor = requireAdminOrHr();
        CompanyEntity company = actor.getCompany();

        String cleanTitle = cleanText(title);
        if (cleanTitle.length() > 200) {
            throw new BadRequestException("Title must be 200 characters or fewer");
        }
        String cleanContent = cleanText(content);

        String resolvedImageUrl = cleanText(imageUrl);
        if (image != null && !image.isEmpty()) {
            String storedPath = fileStorageService.storeAnnouncementImage(image, company.getId());
            resolvedImageUrl = "/api/announcement-image/" + storedPath;
        }

        validateContentOrImage(cleanContent, resolvedImageUrl);

        AnnouncementEntity entity = AnnouncementEntity.builder()
                .title(cleanTitle)
                .content(cleanContent)
                .imageUrl(resolvedImageUrl)
                .pinned(Boolean.TRUE.equals(pinned))
                .active(active == null || active)
                .createdById(actor.getId())
                .createdByName(resolveDisplayName(actor))
                .company(company)
                .build();

        AnnouncementEntity saved = announcementRepository.save(entity);
        return new AnnouncementResponse(saved, company.getId(), company.getCompanyName());
    }

    @Override
    public AnnouncementResponse updateAnnouncement(
            Long id,
            String title,
            String content,
            Boolean pinned,
            Boolean active,
            MultipartFile image,
            Boolean removeImage,
            String imageUrl) {
        UserEntity actor = requireAdminOrHr();
        CompanyEntity company = actor.getCompany();

        AnnouncementEntity entity = announcementRepository
                .findByIdAndCompany_Id(id, company.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Announcement not found"));

        if (title != null) {
            String cleanTitle = cleanText(title);
            if (cleanTitle.length() > 200) {
                throw new BadRequestException("Title must be 200 characters or fewer");
            }
            entity.setTitle(cleanTitle);
        }

        if (content != null) {
            entity.setContent(cleanText(content));
        }

        if (Boolean.TRUE.equals(removeImage)) {
            entity.setImageUrl("");
        } else if (image != null && !image.isEmpty()) {
            String storedPath = fileStorageService.storeAnnouncementImage(image, company.getId());
            entity.setImageUrl("/api/announcement-image/" + storedPath);
        } else if (imageUrl != null) {
            entity.setImageUrl(cleanText(imageUrl));
        }

        validateContentOrImage(entity.getContent(), entity.getImageUrl());

        if (pinned != null) {
            entity.setPinned(pinned);
        }
        if (active != null) {
            entity.setActive(active);
        }

        AnnouncementEntity saved = announcementRepository.save(entity);
        return new AnnouncementResponse(saved, company.getId(), company.getCompanyName());
    }

    @Override
    public AnnouncementResponse setPinned(Long id, boolean pinned) {
        UserEntity actor = requireAdminOrHr();
        CompanyEntity company = actor.getCompany();

        AnnouncementEntity entity = announcementRepository
                .findByIdAndCompany_Id(id, company.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Announcement not found"));
        entity.setPinned(pinned);

        AnnouncementEntity saved = announcementRepository.save(entity);
        return new AnnouncementResponse(saved, company.getId(), company.getCompanyName());
    }

    @Override
    public AnnouncementResponse setStatus(Long id, boolean active) {
        UserEntity actor = requireAdminOrHr();
        CompanyEntity company = actor.getCompany();

        AnnouncementEntity entity = announcementRepository
                .findByIdAndCompany_Id(id, company.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Announcement not found"));
        entity.setActive(active);

        AnnouncementEntity saved = announcementRepository.save(entity);
        return new AnnouncementResponse(saved, company.getId(), company.getCompanyName());
    }

    @Override
    public void deleteAnnouncement(Long id) {
        UserEntity actor = requireAdminOrHr();
        CompanyEntity company = actor.getCompany();

        AnnouncementEntity entity = announcementRepository
                .findByIdAndCompany_Id(id, company.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Announcement not found"));
        announcementRepository.delete(entity);
    }
}
