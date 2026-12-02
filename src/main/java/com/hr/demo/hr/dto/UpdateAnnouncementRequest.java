package com.hr.demo.hr.dto;

import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class UpdateAnnouncementRequest {

    @Size(max = 200, message = "Title must be 200 characters or fewer")
    private String title;

    private String content;
    private String imageUrl;
    private Boolean removeImage;
    private Boolean pinned;
    private Boolean active;
}
