package com.wongsakronDBD.ChangeRequest.controllers;

import com.wongsakronDBD.ChangeRequest.domain.dtos.AttachmentResponseDto;
import com.wongsakronDBD.ChangeRequest.domain.dtos.AttachmentUpdateDto;
import com.wongsakronDBD.ChangeRequest.domain.entities.Attachments;
import com.wongsakronDBD.ChangeRequest.domain.entities.User;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.AttachmentCategory;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.AttachmentType;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.Role;
import com.wongsakronDBD.ChangeRequest.repositories.UserRepository;
import com.wongsakronDBD.ChangeRequest.services.AttachmentService;
import com.wongsakronDBD.ChangeRequest.services.ChangeRequestService;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Paths;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/attachments")
public class AttachmentController {

    private final AttachmentService attachmentService;
    private final ChangeRequestService changeRequestService;
    private final UserRepository userRepository;

    public AttachmentController(AttachmentService attachmentService, ChangeRequestService changeRequestService, UserRepository userRepository) {
        this.attachmentService = attachmentService;
        this.changeRequestService = changeRequestService;
        this.userRepository = userRepository;
    }

    @PostMapping
    public ResponseEntity<AttachmentResponseDto> upload(
            @RequestParam("ownerType") AttachmentType ownerType,
            @RequestParam("ownerId") UUID ownerId,
            @RequestParam(value = "category", required = false) AttachmentCategory category,
            @RequestParam("file") MultipartFile file,
            @AuthenticationPrincipal UserDetails userDetails
    ) throws IOException {
        User currentUser = userRepository.findByUsername(userDetails.getUsername())
                .orElseThrow(() -> new RuntimeException("ไม่พบผู้ใช้งาน"));
        return ResponseEntity.ok(attachmentService.upload(ownerType, ownerId, category, file, currentUser));
    }

    @GetMapping("/by-change-request/{id}")
    public ResponseEntity<List<AttachmentResponseDto>> getByChangeRequest(@PathVariable UUID id,
                                                                          @AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.ok(attachmentService.getByChangeRequestId(id, currentUser(userDetails)));
    }

    @GetMapping("/by-rollback-request/{id}")
    public ResponseEntity<List<AttachmentResponseDto>> getByRollbackRequest(@PathVariable UUID id,
                                                                            @AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.ok(attachmentService.getByRollbackRequest(id, currentUser(userDetails)));
    }

    @GetMapping("/{id}/download")
    public ResponseEntity<Resource> download(@PathVariable UUID id, @AuthenticationPrincipal UserDetails userDetails) {
        Attachments attachment = loadAuthorized(id, userDetails);
        Resource resource = new FileSystemResource(Paths.get(attachment.getFilePath()));
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"" + attachment.getFileName() + "\"")
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .body(resource);
    }

    /** เปิดดูไฟล์แบบ inline (ใช้แสดงตัวอย่างรูป/PDF ในเบราว์เซอร์) */
    @GetMapping("/{id}/view")
    public ResponseEntity<Resource> view(@PathVariable UUID id, @AuthenticationPrincipal UserDetails userDetails) {
        Attachments attachment = loadAuthorized(id, userDetails);
        Resource resource = new FileSystemResource(Paths.get(attachment.getFilePath()));
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "inline; filename=\"" + attachment.getFileName() + "\"")
                .contentType(contentTypeOf(attachment.getFileName()))
                .body(resource);
    }

    /** แก้ไขไฟล์แนบ (ย้ายหมวด/แก้ชื่อที่แสดง) */
    @PutMapping("/{id}")
    public ResponseEntity<AttachmentResponseDto> update(
            @PathVariable UUID id,
            @RequestBody AttachmentUpdateDto dto,
            @AuthenticationPrincipal UserDetails userDetails) {
        User currentUser = currentUser(userDetails);
        requireManage(id, currentUser);
        return ResponseEntity.ok(attachmentService.updateAttachment(id, dto));
    }

    /** ลบไฟล์แนบ */
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable UUID id, @AuthenticationPrincipal UserDetails userDetails) {
        User currentUser = currentUser(userDetails);
        requireManage(id, currentUser);
        attachmentService.deleteAttachment(id);
        return ResponseEntity.noContent().build();
    }

    private User currentUser(UserDetails userDetails) {
        return userRepository.findByUsername(userDetails.getUsername())
                .orElseThrow(() -> new RuntimeException("ไม่พบผู้ใช้งาน"));
    }

    /** แก้ไข/ลบได้: ผู้ที่อัปโหลดไฟล์นั้น หรือ SYSTEM_OWNER / CHANGE_MANAGER / ADMIN และต้องดูคำร้องได้ */
    private void requireManage(UUID attachmentId, User user) {
        Attachments attachment = attachmentService.getAttachment(attachmentId);

        UUID changeRequestId = attachmentService.getRelatedChangeRequestId(attachmentId);
        if (changeRequestId == null || !changeRequestService.canView(changeRequestId, user)) {
            throw new AccessDeniedException("คุณไม่มีสิทธิ์เข้าถึงไฟล์นี้");
        }

        boolean uploader = attachment.getUploadedBy() != null
                && attachment.getUploadedBy().getId().equals(user.getId());
        boolean privileged = user.getRoles().stream().anyMatch(r ->
                r.getRole() == Role.SYSTEM_OWNER || r.getRole() == Role.CHANGE_MANAGER || r.getRole() == Role.ADMIN);

        if (!uploader && !privileged) {
            throw new AccessDeniedException("คุณไม่มีสิทธิ์แก้ไขหรือลบไฟล์นี้");
        }
    }

    private Attachments loadAuthorized(UUID id, UserDetails userDetails) {
        User currentUser = userRepository.findByUsername(userDetails.getUsername())
                .orElseThrow(() -> new RuntimeException("ไม่พบผู้ใช้งาน"));

        UUID changeRequestId = attachmentService.getRelatedChangeRequestId(id);
        if (changeRequestId == null || !changeRequestService.canView(changeRequestId, currentUser)) {
            throw new AccessDeniedException("คุณไม่มีสิทธิ์เข้าถึงไฟล์นี้");
        }
        return attachmentService.getFileForDownload(id);
    }

    private MediaType contentTypeOf(String fileName) {
        String n = fileName == null ? "" : fileName.toLowerCase();
        if (n.endsWith(".png")) return MediaType.IMAGE_PNG;
        if (n.endsWith(".jpg") || n.endsWith(".jpeg")) return MediaType.IMAGE_JPEG;
        if (n.endsWith(".gif")) return MediaType.IMAGE_GIF;
        if (n.endsWith(".webp")) return MediaType.parseMediaType("image/webp");
        if (n.endsWith(".pdf")) return MediaType.APPLICATION_PDF;
        return MediaType.APPLICATION_OCTET_STREAM;
    }
}
