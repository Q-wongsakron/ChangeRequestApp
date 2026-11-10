package com.wongsakronDBD.ChangeRequest.services;

import com.wongsakronDBD.ChangeRequest.domain.dtos.AttachmentResponseDto;
import com.wongsakronDBD.ChangeRequest.domain.entities.Attachments;
import com.wongsakronDBD.ChangeRequest.domain.entities.User;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.AttachmentType;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;
import java.util.UUID;

public interface AttachmentService {
    AttachmentResponseDto upload(AttachmentType ownerType, UUID ownerId,
                                 MultipartFile file, User currentUser) throws IOException;

    List<AttachmentResponseDto> getByChangeRequestId(UUID changeRequestId);

    List<AttachmentResponseDto> getByRollbackRequest(UUID rollbackId);

    Attachments getFileForDownload(UUID attachmentId);
}
