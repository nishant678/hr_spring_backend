package com.hr.demo.hr.controller;

import com.hr.demo.config.OpenApiConfig;
import com.hr.demo.hr.dto.CreateAnnouncementRequest;
import com.hr.demo.hr.dto.UpdateAnnouncementRequest;
import com.hr.demo.hr.service.AnnouncementService;
import com.hr.demo.hr.service.FileStorageService;
import com.hr.demo.reaponse.AnnouncementResponse;
import com.hr.demo.reaponse.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@SecurityRequirement(name = OpenApiConfig.SECURITY_SCHEME_NAME)
@RequiredArgsConstructor
public class AnnouncementController {

    private final AnnouncementService announcementService;
    private final FileStorageService fileStorageService;

    @GetMapping("/api/announcements")
    public ResponseEntity<ApiResponse<List<AnnouncementResponse>>> listAnnouncements(
            @RequestParam(defaultValue = "200") int limit) {
        var list = announcementService.getCompanyAnnouncements(limit);
        return ResponseEntity.ok(new ApiResponse<>(true, "Announcements fetched", list));
    }

    @GetMapping("/api/announcements/active")
    public ResponseEntity<ApiResponse<List<AnnouncementResponse>>> listActiveAnnouncements(
            @RequestParam(defaultValue = "50") int limit) {
        var list = announcementService.getActiveCompanyAnnouncements(limit);
        return ResponseEntity.ok(new ApiResponse<>(true, "Active announcements fetched", list));
    }

    @GetMapping("/api/announcements/{id}")
    public ResponseEntity<ApiResponse<AnnouncementResponse>> getAnnouncement(@PathVariable Long id) {
        var response = announcementService.getAnnouncement(id);
        return ResponseEntity.ok(new ApiResponse<>(true, "Announcement fetched", response));
    }

    @PostMapping(value = "/api/announcements", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<AnnouncementResponse>> createAnnouncementMultipart(
            @RequestParam(value = "title", required = false) String title,
            @RequestParam(value = "content", required = false) String content,
            @RequestParam(value = "pinned", required = false) Boolean pinned,
            @RequestParam(value = "active", required = false) Boolean active,
            @RequestParam(value = "image", required = false) MultipartFile image,
            @RequestParam(value = "imageUrl", required = false) String imageUrl) {
        var response = announcementService.createAnnouncement(title, content, pinned, active, image, imageUrl);
        return ResponseEntity.ok(new ApiResponse<>(true, "Announcement created successfully", response));
    }

    @PostMapping(value = "/api/announcements", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ApiResponse<AnnouncementResponse>> createAnnouncementJson(
            @Valid @RequestBody CreateAnnouncementRequest request) {
        var response = announcementService.createAnnouncement(
                request.getTitle(),
                request.getContent(),
                request.getPinned(),
                request.getActive(),
                null,
                request.getImageUrl()
        );
        return ResponseEntity.ok(new ApiResponse<>(true, "Announcement created successfully", response));
    }

    @PutMapping(value = "/api/announcements/{id}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<AnnouncementResponse>> updateAnnouncementMultipart(
            @PathVariable Long id,
            @RequestParam(value = "title", required = false) String title,
            @RequestParam(value = "content", required = false) String content,
            @RequestParam(value = "pinned", required = false) Boolean pinned,
            @RequestParam(value = "active", required = false) Boolean active,
            @RequestParam(value = "removeImage", required = false) Boolean removeImage,
            @RequestParam(value = "image", required = false) MultipartFile image,
            @RequestParam(value = "imageUrl", required = false) String imageUrl) {
        var response = announcementService.updateAnnouncement(
                id, title, content, pinned, active, image, removeImage, imageUrl
        );
        return ResponseEntity.ok(new ApiResponse<>(true, "Announcement updated successfully", response));
    }

    @PutMapping(value = "/api/announcements/{id}", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ApiResponse<AnnouncementResponse>> updateAnnouncementJson(
            @PathVariable Long id,
            @Valid @RequestBody UpdateAnnouncementRequest request) {
        var response = announcementService.updateAnnouncement(
                id,
                request.getTitle(),
                request.getContent(),
                request.getPinned(),
                request.getActive(),
                null,
                request.getRemoveImage(),
                request.getImageUrl()
        );
        return ResponseEntity.ok(new ApiResponse<>(true, "Announcement updated successfully", response));
    }

    @PatchMapping("/api/announcements/{id}/pin")
    public ResponseEntity<ApiResponse<AnnouncementResponse>> setPinned(
            @PathVariable Long id,
            @RequestParam boolean pinned) {
        var response = announcementService.setPinned(id, pinned);
        return ResponseEntity.ok(new ApiResponse<>(true, "Announcement pin status updated", response));
    }

    @PatchMapping("/api/announcements/{id}/status")
    public ResponseEntity<ApiResponse<AnnouncementResponse>> setStatus(
            @PathVariable Long id,
            @RequestParam boolean active) {
        var response = announcementService.setStatus(id, active);
        return ResponseEntity.ok(new ApiResponse<>(true, "Announcement status updated", response));
    }

    @DeleteMapping("/api/announcements/{id}")
    public ResponseEntity<ApiResponse<Void>> deleteAnnouncement(@PathVariable Long id) {
        announcementService.deleteAnnouncement(id);
        return ResponseEntity.ok(new ApiResponse<>(true, "Announcement deleted", null));
    }

    @GetMapping("/api/announcement-image/**")
    public ResponseEntity<Resource> serveAnnouncementImage(HttpServletRequest request) {
        String marker = "/api/announcement-image/";
        String path = request.getRequestURI()
                .substring(request.getRequestURI().indexOf(marker) + marker.length());
        Resource resource = fileStorageService.loadFile(path);
        String filename = resource.getFilename() != null ? resource.getFilename() : path;
        return ResponseEntity.ok()
                .contentType(contentTypeFor(filename))
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"" + filename + "\"")
                .body(resource);
    }

    private MediaType contentTypeFor(String filename) {
        String name = filename.toLowerCase();
        if (name.endsWith(".png")) return MediaType.IMAGE_PNG;
        if (name.endsWith(".webp")) return MediaType.parseMediaType("image/webp");
        if (name.endsWith(".gif")) return MediaType.IMAGE_GIF;
        if (name.endsWith(".bmp")) return MediaType.parseMediaType("image/bmp");
        return MediaType.IMAGE_JPEG;
    }
}
