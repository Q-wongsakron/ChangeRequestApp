package com.wongsakronDBD.ChangeRequest.domain.dtos;

import com.wongsakronDBD.ChangeRequest.domain.entities.enums.AttachmentCategory;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class AttachmentUpdateDto {
    private AttachmentCategory category;
    private String fileName;
}
