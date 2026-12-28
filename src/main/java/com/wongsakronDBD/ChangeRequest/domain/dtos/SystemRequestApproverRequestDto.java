package com.wongsakronDBD.ChangeRequest.domain.dtos;

import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

import java.util.UUID;

@Getter
@Setter
public class SystemRequestApproverRequestDto {

    @NotNull(message = "กรุณาเลือกผู้ใช้")
    private UUID userId;

    @NotNull(message = "กรุณาระบุระบบ")
    private UUID systemId;
}
