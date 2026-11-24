package com.wongsakronDBD.ChangeRequest.domain.dtos;

import com.wongsakronDBD.ChangeRequest.domain.entities.enums.ChangeCategory;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

import java.util.UUID;

@Getter
@Setter
public class SystemOwnerAssignmentRequestDto {

    @NotNull(message = "กรุณาเลือกผู้ใช้ (System Owner)")
    private UUID userId;

    @NotNull(message = "กรุณาเลือกระบบที่เกี่ยวข้อง")
    private UUID systemId;

    @NotNull(message = "กรุณาเลือกสาย (Hardware/Application)")
    private ChangeCategory ownershipType;
}
