package com.wongsakronDBD.ChangeRequest.domain.dtos;

import com.wongsakronDBD.ChangeRequest.domain.entities.enums.AttachmentCategory;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.AttachmentType;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.UUID;

@Getter
@Setter
public class AttachmentResponseDto {
    private UUID attachmentId;
    private AttachmentType ownerType;
    private AttachmentCategory category;
    private String fileName;
    private String uploadedByName;
    private LocalDateTime uploadedAt;
}
