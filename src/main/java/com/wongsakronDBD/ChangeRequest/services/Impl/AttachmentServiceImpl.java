package com.wongsakronDBD.ChangeRequest.services.Impl;

import com.wongsakronDBD.ChangeRequest.domain.dtos.AttachmentResponseDto;
import com.wongsakronDBD.ChangeRequest.domain.entities.Attachments;
import com.wongsakronDBD.ChangeRequest.domain.entities.ChangeRequest;
import com.wongsakronDBD.ChangeRequest.domain.entities.RollbackRequest;
import com.wongsakronDBD.ChangeRequest.domain.entities.User;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.AttachmentType;
import com.wongsakronDBD.ChangeRequest.mappers.AttachmentMapper;
import com.wongsakronDBD.ChangeRequest.repositories.AttachmentRepository;
import com.wongsakronDBD.ChangeRequest.repositories.ChangeRequestRepository;
import com.wongsakronDBD.ChangeRequest.repositories.RollbackRequestRepository;
import com.wongsakronDBD.ChangeRequest.services.AttachmentService;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.UUID;

@Service
public class AttachmentServiceImpl implements AttachmentService {


    private static final String UPLOAD_DIR = "uploads/";

    private final AttachmentRepository attachmentRepository;
    private final ChangeRequestRepository changeRequestRepository;
    private final RollbackRequestRepository rollbackRequestRepository;
    private final AttachmentMapper mapper;

    public AttachmentServiceImpl(AttachmentRepository attachmentRepository, ChangeRequestRepository changeRequestRepository, RollbackRequestRepository rollbackRequestRepository, AttachmentMapper mapper) {
        this.attachmentRepository = attachmentRepository;
        this.changeRequestRepository = changeRequestRepository;
        this.rollbackRequestRepository = rollbackRequestRepository;
        this.mapper = mapper;
    }

    @Override
    public AttachmentResponseDto upload(AttachmentType ownerType, UUID ownerId, MultipartFile file, User currentUser) throws IOException {
        if (file.isEmpty()) {
            throw new IllegalArgumentException("กรุณาแนบไฟล์");
        }

        Attachments attachment = new Attachments();
        attachment.setOwnerType(ownerType);

        // recheck
        if(ownerType == AttachmentType.CHANGE_REQUEST){
            ChangeRequest cr = changeRequestRepository.findById(ownerId).orElseThrow(() -> new RuntimeException("ไม่พบคำร้องนี้"));
            attachment.setChangeRequest(cr);
            attachment.setRollbackRequest(null);
        }else {
            RollbackRequest rb = rollbackRequestRepository.findById(ownerId)
                    .orElseThrow(() -> new RuntimeException("ไม่พบคำร้อง Rollback นี้"));
            attachment.setRollbackRequest(rb);
            attachment.setChangeRequest(null);
        }

        Files.createDirectories(Paths.get(UPLOAD_DIR));
        String storedName = UUID.randomUUID() + "_" + file.getOriginalFilename();
        Path path = Paths.get(UPLOAD_DIR, storedName);
        Files.copy(file.getInputStream(), path, StandardCopyOption.REPLACE_EXISTING);

        attachment.setFileName(file.getOriginalFilename());
        attachment.setFilePath(path.toString());
        attachment.setUploadedBy(currentUser);

        Attachments saved = attachmentRepository.save(attachment);
        return mapper.toDto(saved);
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
}
