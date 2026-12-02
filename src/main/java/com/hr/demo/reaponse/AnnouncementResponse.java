package com.hr.demo.reaponse;

import com.hr.demo.hr.entity.AnnouncementEntity;
import lombok.Getter;

import java.time.LocalDateTime;

@Getter
public class AnnouncementResponse {

    private final Long id;
    private final Long companyId;
    private final String companyName;
    private final String title;
    private final String content;
    private final String imageUrl;
    private final boolean pinned;
    private final boolean active;
    private final Long createdById;
    private final String createdByName;
    private final LocalDateTime createdAt;
    private final LocalDateTime updatedAt;

    public AnnouncementResponse(AnnouncementEntity entity, Long companyId, String companyName) {
        this.id = entity.getId();
        this.companyId = companyId;
        this.companyName = companyName != null ? companyName : "";
        this.title = entity.getTitle() != null ? entity.getTitle() : "";
        this.content = entity.getContent() != null ? entity.getContent() : "";
        this.imageUrl = entity.getImageUrl() != null ? entity.getImageUrl() : "";
        this.pinned = entity.isPinned();
        this.active = entity.isActive();
        this.createdById = entity.getCreatedById();
        this.createdByName = entity.getCreatedByName() != null ? entity.getCreatedByName() : "";
        this.createdAt = entity.getCreatedAt();
        this.updatedAt = entity.getUpdatedAt();
    }
}
