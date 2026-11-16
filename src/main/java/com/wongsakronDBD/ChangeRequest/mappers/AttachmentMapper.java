package com.wongsakronDBD.ChangeRequest.mappers;

import com.wongsakronDBD.ChangeRequest.domain.dtos.AttachmentResponseDto;
import com.wongsakronDBD.ChangeRequest.domain.entities.Attachments;
import org.springframework.stereotype.Component;

@Component
public class AttachmentMapper {

    public AttachmentResponseDto toDto(Attachments entity) {
        AttachmentResponseDto dto = new AttachmentResponseDto();
        dto.setAttachmentId(entity.getAttachmentId());
        dto.setOwnerType(entity.getOwnerType());
        dto.setCategory(entity.getCategory());
        dto.setFileName(entity.getFileName());
        if (entity.getUploadedBy() != null) {
            dto.setUploadedByName(entity.getUploadedBy().getFullName());
        }
        dto.setUploadedAt(entity.getUploadedAt());
        return dto;
    }
}
