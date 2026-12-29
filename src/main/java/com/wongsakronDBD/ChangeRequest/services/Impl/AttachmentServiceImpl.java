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
import com.wongsakronDBD.ChangeRequest.services.ChangeRequestService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.access.AccessDeniedException;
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

    private final AttachmentRepository attachmentRepository;
    private final ChangeRequestRepository changeRequestRepository;
    private final RollbackRequestRepository rollbackRequestRepository;
    private final ChangeRequestService changeRequestService;
    private final AttachmentMapper mapper;
    private final String uploadDir;
    private final Set<String> allowedExtensions;
    private final long maxSizeBytes;

    public AttachmentServiceImpl(AttachmentRepository attachmentRepository,
                                 ChangeRequestRepository changeRequestRepository,
                                 RollbackRequestRepository rollbackRequestRepository,
                                 ChangeRequestService changeRequestService,
                                 AttachmentMapper mapper,
                                 @Value("${app.upload-dir:uploads/}") String uploadDir,
                                 @Value("${app.upload.allowed-extensions:pdf,docx,xlsx,png,jpg,jpeg}") String allowedExtensions,
                                 @Value("${app.upload.max-size-bytes:26214400}") long maxSizeBytes) {
        this.attachmentRepository = attachmentRepository;
        this.changeRequestRepository = changeRequestRepository;
        this.rollbackRequestRepository = rollbackRequestRepository;
        this.changeRequestService = changeRequestService;
        this.mapper = mapper;
        this.uploadDir = uploadDir;
        this.maxSizeBytes = maxSizeBytes;
        this.allowedExtensions = java.util.Arrays.stream(allowedExtensions.split(","))
                .map(s -> s.trim().toLowerCase(Locale.ROOT))
                .filter(s -> !s.isEmpty())
                .collect(java.util.stream.Collectors.toUnmodifiableSet());
    }

    @Override
    public AttachmentResponseDto upload(AttachmentType ownerType, UUID ownerId, AttachmentCategory category,
                                        MultipartFile file, User currentUser) throws IOException {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("กรุณาแนบไฟล์");
        }
        String ext = validateFile(file);

        Attachments attachment = new Attachments();
        attachment.setOwnerType(ownerType);
        attachment.setCategory(category != null ? category : AttachmentCategory.GENERAL);

        // recheck + ตรวจสิทธิ์การเข้าถึงคำร้องต้นทาง (กัน IDOR: อัปโหลดข้ามคำร้องของผู้อื่น)
        if (ownerType == AttachmentType.CHANGE_REQUEST) {
            ChangeRequest cr = changeRequestRepository.findById(ownerId).orElseThrow(() -> new RuntimeException("ไม่พบคำร้องนี้"));
            requireCanView(cr, currentUser);
            attachment.setChangeRequest(cr);
            attachment.setRollbackRequest(null);
        } else {
            RollbackRequest rb = rollbackRequestRepository.findById(ownerId)
                    .orElseThrow(() -> new RuntimeException("ไม่พบคำร้อง Rollback นี้"));
            requireCanView(rb.getChangeRequest(), currentUser);
            attachment.setRollbackRequest(rb);
            attachment.setChangeRequest(null);
        }

        Files.createDirectories(Paths.get(uploadDir));
        // ตั้งชื่อไฟล์ที่เก็บเป็น UUID ล้วน (กัน path traversal / ชื่อไฟล์ซ้ำ) แล้วเก็บชื่อเดิมไว้แสดงผล
        String storedName = UUID.randomUUID().toString() + (ext.isEmpty() ? "" : "." + ext);
        Path path = Paths.get(uploadDir, storedName);
        try (java.io.InputStream in = file.getInputStream()) {
            Files.copy(in, path, StandardCopyOption.REPLACE_EXISTING);
        }

        attachment.setFileName(file.getOriginalFilename());
        attachment.setFilePath(path.toString());
        attachment.setUploadedBy(currentUser);

        Attachments saved = attachmentRepository.save(attachment);

        // ซิงก์ "มีเอกสาร/หลักฐานที่แนบ" ให้คำร้อง เมื่อมีการแนบไฟล์หมวดผลการดำเนินงาน/ผลการทดสอบระบบ
        if (ownerType == AttachmentType.CHANGE_REQUEST && attachment.getChangeRequest() != null) {
            ChangeRequest cr = attachment.getChangeRequest();
            boolean changed = false;
            if (attachment.getCategory() == AttachmentCategory.EXECUTION_RESULT
                    && !Boolean.TRUE.equals(cr.getExecutionResultEvidence())) {
                cr.setExecutionResultEvidence(true);
                changed = true;
            }
            if (attachment.getCategory() == AttachmentCategory.TEST_RESULT
                    && !Boolean.TRUE.equals(cr.getTestResultEvidence())) {
                cr.setTestResultEvidence(true);
                changed = true;
            }
            if (changed) {
                changeRequestRepository.save(cr);
            }
        }

        return mapper.toDto(saved);
    }

    /** ตรวจชนิด/ขนาดไฟล์ แล้วคืนนามสกุล (ตัวพิมพ์เล็ก) */
    private String validateFile(MultipartFile file) {
        String name = file.getOriginalFilename() == null ? "" : file.getOriginalFilename();
        String ext = name.contains(".") ? name.substring(name.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT) : "";

        if (ext.isEmpty() || !allowedExtensions.contains(ext)) {
            throw new IllegalArgumentException("รองรับเฉพาะไฟล์: " + String.join(", ", allowedExtensions));
        }
        if (file.getSize() > maxSizeBytes) {
            throw new IllegalArgumentException("ไฟล์ใหญ่เกินกำหนด (สูงสุด " + (maxSizeBytes / (1024 * 1024)) + " MB)");
        }
        return ext;
    }

    @Override
    public List<AttachmentResponseDto> getByChangeRequestId(UUID changeRequestId, User currentUser) {
        ChangeRequest cr = changeRequestRepository.findById(changeRequestId)
                .orElseThrow(() -> new RuntimeException("ไม่พบคำร้องนี้"));
        requireCanView(cr, currentUser);
        return attachmentRepository.findByChangeRequestChangeId(changeRequestId).stream()
                .map(mapper::toDto)
                .toList();
    }

    @Override
    public List<AttachmentResponseDto> getByRollbackRequest(UUID rollbackId, User currentUser) {
        RollbackRequest rb = rollbackRequestRepository.findById(rollbackId)
                .orElseThrow(() -> new RuntimeException("ไม่พบคำร้อง Rollback นี้"));
        requireCanView(rb.getChangeRequest(), currentUser);
        return attachmentRepository.findByRollbackRequestRollbackId(rollbackId).stream()
                .map(mapper::toDto)
                .toList();
    }

    /** ตรวจสิทธิ์เข้าถึงคำร้องต้นทาง (ต้องมี CR และผู้ใช้ต้องดูได้) */
    private void requireCanView(ChangeRequest cr, User currentUser) {
        if (cr == null || currentUser == null || !changeRequestService.canView(cr.getChangeId(), currentUser)) {
            throw new AccessDeniedException("คุณไม่มีสิทธิ์เข้าถึงไฟล์แนบของคำร้องนี้");
        }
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
        ChangeRequest cr = attachment.getChangeRequest();
        AttachmentCategory cat = attachment.getCategory();
        // ลบไฟล์จริงในดิสก์ (ถ้าลบไม่ได้ก็ยังลบ record ต่อ)
        try {
            Files.deleteIfExists(Paths.get(attachment.getFilePath()));
        } catch (IOException ex) {
            // ignore — ไฟล์อาจถูกลบไปแล้ว
        }
        attachmentRepository.delete(attachment);
        attachmentRepository.flush();

        // ถ้าเป็นหมวด "ผลการดำเนินงาน/ผลการทดสอบระบบ" และไม่เหลือไฟล์ในหมวดนั้นแล้ว → เอาติ๊ก "มี" ออก
        if (cr != null && (cat == AttachmentCategory.EXECUTION_RESULT || cat == AttachmentCategory.TEST_RESULT)) {
            boolean remain = attachmentRepository.findByChangeRequestChangeId(cr.getChangeId()).stream()
                    .anyMatch(a -> a != null && a.getCategory() == cat
                            && !attachmentId.equals(a.getAttachmentId()));
            boolean changed = false;
            if (cat == AttachmentCategory.EXECUTION_RESULT && remain == false
                    && Boolean.TRUE.equals(cr.getExecutionResultEvidence())) {
                cr.setExecutionResultEvidence(false);
                changed = true;
            }
            if (cat == AttachmentCategory.TEST_RESULT && remain == false
                    && Boolean.TRUE.equals(cr.getTestResultEvidence())) {
                cr.setTestResultEvidence(false);
                changed = true;
            }
            if (changed) {
                changeRequestRepository.save(cr);
            }
        }
    }

    @Override
    public UUID getRelatedChangeRequestId(UUID attachmentId) {
        return attachmentRepository.findRelatedChangeRequestId(attachmentId).orElse(null);
    }
}
