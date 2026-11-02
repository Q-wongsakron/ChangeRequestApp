package com.wongsakronDBD.ChangeRequest.domain.dtos;

import com.wongsakronDBD.ChangeRequest.domain.entities.enums.AttachmentType;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

import java.util.UUID;

@Getter
@Setter
public class AttachmentUploadRequestDto {

    @NotNull(message = "กรุณาระบุประเภทเจ้าของไฟล์ ย้อนคืนหรือคำร้อง")
    private AttachmentType attachmentOwnType;

    @NotNull(message = "กรุณาระบุคำร้องที่เกี่ยวข้อง")
    private UUID ownId;
}
