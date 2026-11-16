package com.wongsakronDBD.ChangeRequest.services.Impl;

import com.wongsakronDBD.ChangeRequest.domain.dtos.AttachmentResponseDto;
import com.wongsakronDBD.ChangeRequest.domain.dtos.AttachmentUpdateDto;
import com.wongsakronDBD.ChangeRequest.domain.entities.Attachments;
import com.wongsakronDBD.ChangeRequest.domain.entities.ChangeRequest;
import com.wongsakronDBD.ChangeRequest.domain.entities.RollbackRequest;
import com.wongsakronDBD.ChangeRequest.domain.entities.User;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.AttachmentCategory;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.AttachmentType;
import com.wongsakronDBD.ChangeRequest.mappers.AttachmentMapper;
import com.wongsakronDBD.ChangeRequest.repositories.AttachmentRepository;
import com.wongsakronDBD.ChangeRequest.repositories.ChangeRequestRepository;
import com.wongsakronDBD.ChangeRequest.repositories.RollbackRequestRepository;
import com.wongsakronDBD.ChangeRequest.services.AttachmentService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

@Service
@Transactional
public class AttachmentServiceImpl implements AttachmentService {

    // รองรับเฉพาะ PDF และรูปภาพ
    private static final Set<String> ALLOWED_CONTENT_TYPES = Set.of(
            "application/pdf",
            "image/png", "image/jpeg", "image/jpg", "image/pjpeg", "image/webp", "image/gif");
    private static final Set<String> ALLOWED_EXTENSIONS = Set.of(
            "pdf", "png", "jpg", "jpeg", "webp", "gif");

    private final AttachmentRepository attachmentRepository;
    private final ChangeRequestRepository changeRequestRepository;
    private final RollbackRequestRepository rollbackRequestRepository;
    private final AttachmentMapper mapper;
    private final String uploadDir;

    public AttachmentServiceImpl(AttachmentRepository attachmentRepository,
                                 ChangeRequestRepository changeRequestRepository,
                                 RollbackRequestRepository rollbackRequestRepository,
                                 AttachmentMapper mapper,
                                 @Value("${app.upload-dir:uploads/}") String uploadDir) {
        this.attachmentRepository = attachmentRepository;
        this.changeRequestRepository = changeRequestRepository;
        this.rollbackRequestRepository = rollbackRequestRepository;
        this.mapper = mapper;
        this.uploadDir = uploadDir;
    }

    @Override
    public AttachmentResponseDto upload(AttachmentType ownerType, UUID ownerId, AttachmentCategory category,
                                        MultipartFile file, User currentUser) throws IOException {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("กรุณาแนบไฟล์");
        }
        validateFileType(file);

        Attachments attachment = new Attachments();
        attachment.setOwnerType(ownerType);
        attachment.setCategory(category != null ? category : AttachmentCategory.GENERAL);

        // recheck
        if (ownerType == AttachmentType.CHANGE_REQUEST) {
            ChangeRequest cr = changeRequestRepository.findById(ownerId).orElseThrow(() -> new RuntimeException("ไม่พบคำร้องนี้"));
            attachment.setChangeRequest(cr);
            attachment.setRollbackRequest(null);
        } else {
            RollbackRequest rb = rollbackRequestRepository.findById(ownerId)
                    .orElseThrow(() -> new RuntimeException("ไม่พบคำร้อง Rollback นี้"));
            attachment.setRollbackRequest(rb);
            attachment.setChangeRequest(null);
        }

        Files.createDirectories(Paths.get(uploadDir));
        String storedName = UUID.randomUUID() + "_" + file.getOriginalFilename();
        Path path = Paths.get(uploadDir, storedName);
        Files.copy(file.getInputStream(), path, StandardCopyOption.REPLACE_EXISTING);

        attachment.setFileName(file.getOriginalFilename());
        attachment.setFilePath(path.toString());
        attachment.setUploadedBy(currentUser);

        Attachments saved = attachmentRepository.save(attachment);
        return mapper.toDto(saved);
    }

    private void validateFileType(MultipartFile file) {
        String contentType = file.getContentType() == null ? "" : file.getContentType().toLowerCase(Locale.ROOT).trim();
        String name = file.getOriginalFilename() == null ? "" : file.getOriginalFilename();
        String ext = name.contains(".") ? name.substring(name.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT) : "";

        boolean ok = ALLOWED_CONTENT_TYPES.contains(contentType) || ALLOWED_EXTENSIONS.contains(ext);
        if (!ok) {
            throw new IllegalArgumentException("รองรับเฉพาะไฟล์ PDF และรูปภาพ (PNG, JPG, WEBP, GIF) เท่านั้น");
        }
    }

    @Override
    public List<AttachmentResponseDto> getByChangeRequestId(UUID changeRequestId) {
        ChangeRequest cr = changeRequestRepository.findById(changeRequestId)
                .orElseThrow(() -> new RuntimeException("ไม่พบคำร้องนี้"));
        return attachmentRepository.findByChangeRequestChangeId(changeRequestId).stream()
                .map(mapper::toDto)
                .toList();
    }

    @Override
    public List<AttachmentResponseDto> getByRollbackRequest(UUID rollbackId) {
        RollbackRequest rb = rollbackRequestRepository.findById(rollbackId)
                .orElseThrow(() -> new RuntimeException("ไม่พบคำร้อง Rollback นี้"));
        return attachmentRepository.findByRollbackRequestRollbackId(rollbackId).stream()
                .map(mapper::toDto)
                .toList();
    }

    @Override
    public Attachments getFileForDownload(UUID attachmentId) {
        return attachmentRepository.findById(attachmentId)
                .orElseThrow(() -> new RuntimeException("ไม่พบไฟล์นี้"));
    }

    @Override
    public Attachments getAttachment(UUID attachmentId) {
        return attachmentRepository.findById(attachmentId)
                .orElseThrow(() -> new RuntimeException("ไม่พบไฟล์นี้"));
    }

    @Override
    public AttachmentResponseDto updateAttachment(UUID attachmentId, AttachmentUpdateDto dto) {
        Attachments attachment = attachmentRepository.findById(attachmentId)
                .orElseThrow(() -> new RuntimeException("ไม่พบไฟล์นี้"));
        if (dto.getCategory() != null) {
            attachment.setCategory(dto.getCategory());
        }
        if (dto.getFileName() != null && !dto.getFileName().isBlank()) {
            attachment.setFileName(dto.getFileName().trim());
        }
        return mapper.toDto(attachmentRepository.save(attachment));
    }

    @Override
    public void deleteAttachment(UUID attachmentId) {
        Attachments attachment = attachmentRepository.findById(attachmentId)
                .orElseThrow(() -> new RuntimeException("ไม่พบไฟล์นี้"));
        // ลบไฟล์จริงในดิสก์ (ถ้าลบไม่ได้ก็ยังลบ record ต่อ)
        try {
            Files.deleteIfExists(Paths.get(attachment.getFilePath()));
        } catch (IOException ex) {
            // ignore — ไฟล์อาจถูกลบไปแล้ว
        }
        attachmentRepository.delete(attachment);
    }

    @Override
    public UUID getRelatedChangeRequestId(UUID attachmentId) {
        return attachmentRepository.findRelatedChangeRequestId(attachmentId).orElse(null);
    }
}
