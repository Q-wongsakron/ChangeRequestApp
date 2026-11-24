package com.wongsakronDBD.ChangeRequest.services;

import com.wongsakronDBD.ChangeRequest.domain.dtos.AttachmentResponseDto;
import com.wongsakronDBD.ChangeRequest.domain.dtos.AttachmentUpdateDto;
import com.wongsakronDBD.ChangeRequest.domain.entities.Attachments;
import com.wongsakronDBD.ChangeRequest.domain.entities.User;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.AttachmentCategory;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.AttachmentType;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;
import java.util.UUID;

public interface AttachmentService {
    AttachmentResponseDto upload(AttachmentType ownerType, UUID ownerId, AttachmentCategory category,
                                 MultipartFile file, User currentUser) throws IOException;

    AttachmentResponseDto updateAttachment(UUID attachmentId, AttachmentUpdateDto dto);

    void deleteAttachment(UUID attachmentId);

    Attachments getAttachment(UUID attachmentId);

    List<AttachmentResponseDto> getByChangeRequestId(UUID changeRequestId, User currentUser);

    List<AttachmentResponseDto> getByRollbackRequest(UUID rollbackId, User currentUser);

    Attachments getFileForDownload(UUID attachmentId);

    // ใช้ตรวจสิทธิ์ก่อนดาวน์โหลด: คืน changeRequestId ที่ไฟล์สังกัด (null ถ้าหาไม่เจอ)
    UUID getRelatedChangeRequestId(UUID attachmentId);
}
