package com.hr.demo.hr.service;

import com.hr.demo.reaponse.AnnouncementResponse;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

public interface AnnouncementService {

    List<AnnouncementResponse> getCompanyAnnouncements(int limit);

    List<AnnouncementResponse> getActiveCompanyAnnouncements(int limit);

    AnnouncementResponse getAnnouncement(Long id);

    AnnouncementResponse createAnnouncement(
        String title,
        String content,
        Boolean pinned,
        Boolean active,
        MultipartFile image,
        String imageUrl
    );

    AnnouncementResponse updateAnnouncement(
        Long id,
        String title,
        String content,
        Boolean pinned,
        Boolean active,
        MultipartFile image,
        Boolean removeImage,
        String imageUrl
    );

    AnnouncementResponse setPinned(Long id, boolean pinned);

    AnnouncementResponse setStatus(Long id, boolean active);

    void deleteAnnouncement(Long id);
}
